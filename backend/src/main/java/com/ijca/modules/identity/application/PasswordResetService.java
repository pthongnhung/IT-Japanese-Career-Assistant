package com.ijca.modules.identity.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.identity.api.EmailLocaleRequest;
import com.ijca.modules.identity.api.MessageKeyResponse;
import com.ijca.modules.identity.api.PasswordResetConfirmRequest;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.domain.AuthEmailOutbox;
import com.ijca.modules.identity.domain.AuthToken;
import com.ijca.modules.identity.domain.AuthTokenPurpose;
import com.ijca.modules.identity.domain.AuthValidationRules;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.AuthEmailOutboxRepository;
import com.ijca.modules.identity.infrastructure.AuthRefreshTokenRepository;
import com.ijca.modules.identity.infrastructure.AuthSessionRepository;
import com.ijca.modules.identity.infrastructure.AuthTokenRepository;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import com.ijca.shared.security.AuthProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dịch vụ yêu cầu và xác nhận đặt lại mật khẩu một lần (API-006, API-007; FR-AUTH-006, FR-AUTH-007).
 * Luôn thu hồi toàn bộ phiên đang hoạt động sau khi đổi mật khẩu thành công (TC-013).
 */
@Service
public class PasswordResetService {

    private static final String OP_REQUEST_RESET = "API-006:POST:/api/v1/password-resets";
    private static final String RESET_MESSAGE_KEY = "auth.password_reset.check_inbox";
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofMinutes(15);

    private final AccountRepository accountRepository;
    private final AuthTokenRepository authTokenRepository;
    private final AuthEmailOutboxRepository authEmailOutboxRepository;
    private final AuthSessionRepository authSessionRepository;
    private final AuthRefreshTokenRepository authRefreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties authProperties;
    private final InMemoryAuthRateLimiter rateLimiter;
    private final PublicIdempotencyCache publicIdempotencyCache;
    private final ObjectMapper objectMapper;

    public PasswordResetService(
            AccountRepository accountRepository,
            AuthTokenRepository authTokenRepository,
            AuthEmailOutboxRepository authEmailOutboxRepository,
            AuthSessionRepository authSessionRepository,
            AuthRefreshTokenRepository authRefreshTokenRepository,
            PasswordEncoder passwordEncoder,
            AuthProperties authProperties,
            InMemoryAuthRateLimiter rateLimiter,
            PublicIdempotencyCache publicIdempotencyCache,
            ObjectMapper objectMapper
    ) {
        this.accountRepository = accountRepository;
        this.authTokenRepository = authTokenRepository;
        this.authEmailOutboxRepository = authEmailOutboxRepository;
        this.authSessionRepository = authSessionRepository;
        this.authRefreshTokenRepository = authRefreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.authProperties = authProperties;
        this.rateLimiter = rateLimiter;
        this.publicIdempotencyCache = publicIdempotencyCache;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public MessageKeyResponse requestReset(EmailLocaleRequest request, String rawIdempotencyKey, String clientIp) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST_BODY", "request.body.malformed", List.of(), false);
        }
        AuthValidationRules.rejectUnknownFields(request.getUnknownFields());
        String idempotencyKey = IdempotencyHeaderSupport.requireValidKey(rawIdempotencyKey);
        String email = AuthValidationRules.requireValidEmail(request.getEmail());
        String locale = AuthValidationRules.requireValidLocale(request.getLocale());

        Instant now = Instant.now();
        String requestHash = IdempotencyHeaderSupport.sha256Canonical(email, locale);
        Optional<PublicIdempotencyCache.Entry> replay =
                publicIdempotencyCache.findOrRejectConflict(OP_REQUEST_RESET, idempotencyKey, requestHash, now);
        if (replay.isPresent()) {
            return deserializeMessageKey(replay.get().bodyJson());
        }

        // Hạn mức áp dụng cho cả định danh chưa tồn tại (API-006 / TC-012)
        int maxRequests = authProperties.getRateLimit().getPublicAuthMaxPer15m();
        rateLimiter.checkAndConsume("pwdreset:ip:" + normalizeIp(clientIp), maxRequests, RATE_LIMIT_WINDOW, now);
        rateLimiter.checkAndConsume("pwdreset:email:" + AuthValidationRules.sha256Hex(email), maxRequests, RATE_LIMIT_WINDOW, now);

        accountRepository.findByEmailKey(email)
                .filter(account -> account.getStatus() != AccountStatus.DELETED)
                .ifPresent(account -> {
                    authTokenRepository.invalidateActiveByUserAndPurpose(
                            account.getId(), AuthTokenPurpose.PASSWORD_RESET, now);
                    issueResetTokenAndOutbox(account, locale, now);
                });

        MessageKeyResponse response = new MessageKeyResponse(RESET_MESSAGE_KEY);
        publicIdempotencyCache.store(OP_REQUEST_RESET, idempotencyKey, requestHash, 202, serializeJson(response), now);
        return response;
    }

    @Transactional
    public void confirmReset(PasswordResetConfirmRequest request, String rawIdempotencyKey) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST_BODY", "request.body.malformed", List.of(), false);
        }
        AuthValidationRules.rejectUnknownFields(request.getUnknownFields());
        IdempotencyHeaderSupport.requireValidKey(rawIdempotencyKey);
        String rawToken = AuthValidationRules.requireNonBlankField(
                request.getToken(), "token", 4000, "auth.validation.token_required");
        String newPassword = AuthValidationRules.requireValidPassword(request.getPassword());

        Instant now = Instant.now();
        String tokenHash = AuthValidationRules.sha256Hex(rawToken);
        AuthToken token = authTokenRepository.findByTokenHashAndPurpose(tokenHash, AuthTokenPurpose.PASSWORD_RESET)
                .orElseThrow(this::tokenGoneException);

        if (token.isConsumed() || token.isExpiredAt(now)) {
            throw tokenGoneException();
        }

        Account account = accountRepository.findById(token.getUserId())
                .orElseThrow(this::tokenGoneException);

        if (passwordEncoder.matches(newPassword, account.getPasswordHash())) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "PASSWORD_SAME_AS_CURRENT",
                    "auth.password_reset.same_as_current",
                    List.of("password"),
                    false
            );
        }

        int consumed = authTokenRepository.consumeAtomically(token.getId(), now);
        if (consumed != 1) {
            throw tokenGoneException();
        }

        account.changePasswordHash(passwordEncoder.encode(newPassword), now);
        accountRepository.saveAndFlush(account);

        // Thu hồi toàn bộ phiên và refresh token đang hoạt động (TC-013)
        authSessionRepository.revokeAllForUser(account.getId(), "PASSWORD_RESET", now);
        authRefreshTokenRepository.revokeAllForUser(account.getId(), now);
    }

    private void issueResetTokenAndOutbox(Account account, String locale, Instant now) {
        String rawToken = AuthValidationRules.generateOpaqueToken();
        String tokenHash = AuthValidationRules.sha256Hex(rawToken);
        Instant expiresAt = now.plus(Duration.ofMinutes(authProperties.getPasswordResetTokenTtlMinutes()));

        AuthToken token = new AuthToken(
                UUID.randomUUID(),
                account.getId(),
                AuthTokenPurpose.PASSWORD_RESET,
                tokenHash,
                expiresAt,
                now
        );
        authTokenRepository.saveAndFlush(token);

        String subject = "ja".equals(locale)
                ? "[IJCA] パスワード再設定のご案内"
                : "[IJCA] Yêu cầu đặt lại mật khẩu";
        String body = "ja".equals(locale)
                ? "以下の再設定コードを15分以内に入力して新しいパスワードを設定してください。"
                : "Vui lòng sử dụng mã một lần trong vòng 15 phút để đặt mật khẩu mới.";
        String devPreview = authProperties.getDevOutboxEndpoint().isEnabled() ? rawToken : null;

        AuthEmailOutbox outbox = new AuthEmailOutbox(
                UUID.randomUUID(),
                account.getId(),
                account.getEmailKey(),
                locale,
                AuthTokenPurpose.PASSWORD_RESET.name(),
                subject,
                body,
                devPreview,
                "SENT_LOCAL",
                now,
                now
        );
        authEmailOutboxRepository.saveAndFlush(outbox);
    }

    private ApiException tokenGoneException() {
        return new ApiException(
                HttpStatus.GONE,
                "TOKEN_EXPIRED_OR_USED",
                "auth.password_reset.token_invalid_or_expired",
                List.of("token"),
                false
        );
    }

    private String normalizeIp(String ip) {
        return (ip == null || ip.isBlank()) ? "unknown" : ip.trim();
    }

    private String serializeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize response", ex);
        }
    }

    private MessageKeyResponse deserializeMessageKey(String json) {
        try {
            return objectMapper.readValue(json, MessageKeyResponse.class);
        } catch (JsonProcessingException ex) {
            return new MessageKeyResponse(RESET_MESSAGE_KEY);
        }
    }
}
