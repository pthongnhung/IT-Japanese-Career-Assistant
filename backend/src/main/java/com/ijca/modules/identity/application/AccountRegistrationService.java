package com.ijca.modules.identity.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.identity.api.EmailLocaleRequest;
import com.ijca.modules.identity.api.MessageKeyResponse;
import com.ijca.modules.identity.api.RegisterAccountRequest;
import com.ijca.modules.identity.api.VerificationResponse;
import com.ijca.modules.identity.api.VerifyEmailRequest;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountRole;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.domain.AuthEmailOutbox;
import com.ijca.modules.identity.domain.AuthToken;
import com.ijca.modules.identity.domain.AuthTokenPurpose;
import com.ijca.modules.identity.domain.AuthValidationRules;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.AuthEmailOutboxRepository;
import com.ijca.modules.identity.infrastructure.AuthTokenRepository;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import com.ijca.shared.security.AuthProperties;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dịch vụ đăng ký tài khoản & xác minh email một lần (API-001, AUX-001, API-002; FR-AUTH-001, FR-AUTH-002).
 */
@Service
public class AccountRegistrationService {

    private static final String OP_REGISTER = "API-001:POST:/api/v1/accounts";
    private static final String OP_RESEND = "AUX-001:POST:/api/v1/verifications/resend";
    private static final String REGISTER_MESSAGE_KEY = "auth.register.check_inbox";
    private static final String RESEND_MESSAGE_KEY = "auth.verification.resent";
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofMinutes(15);

    private final AccountRepository accountRepository;
    private final AuthTokenRepository authTokenRepository;
    private final AuthEmailOutboxRepository authEmailOutboxRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthProperties authProperties;
    private final InMemoryAuthRateLimiter rateLimiter;
    private final PublicIdempotencyCache publicIdempotencyCache;
    private final ObjectMapper objectMapper;

    public AccountRegistrationService(
            AccountRepository accountRepository,
            AuthTokenRepository authTokenRepository,
            AuthEmailOutboxRepository authEmailOutboxRepository,
            PasswordEncoder passwordEncoder,
            AuthProperties authProperties,
            InMemoryAuthRateLimiter rateLimiter,
            PublicIdempotencyCache publicIdempotencyCache,
            ObjectMapper objectMapper
    ) {
        this.accountRepository = accountRepository;
        this.authTokenRepository = authTokenRepository;
        this.authEmailOutboxRepository = authEmailOutboxRepository;
        this.passwordEncoder = passwordEncoder;
        this.authProperties = authProperties;
        this.rateLimiter = rateLimiter;
        this.publicIdempotencyCache = publicIdempotencyCache;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public MessageKeyResponse register(RegisterAccountRequest request, String rawIdempotencyKey, String clientIp) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST_BODY", "request.body.malformed", List.of(), false);
        }
        AuthValidationRules.rejectUnknownFields(request.getUnknownFields());
        String idempotencyKey = IdempotencyHeaderSupport.requireValidKey(rawIdempotencyKey);
        String email = AuthValidationRules.requireValidEmail(request.getEmail());
        String password = AuthValidationRules.requireValidPassword(request.getPassword());
        String locale = AuthValidationRules.requireValidLocale(request.getLocale());
        String termsVersion = AuthValidationRules.requireNonBlankField(
                request.getTermsVersion(), "termsVersion", 64, "auth.validation.terms_required");

        Instant now = Instant.now();
        String requestHash = IdempotencyHeaderSupport.sha256Canonical(email, locale, termsVersion);
        Optional<PublicIdempotencyCache.Entry> replay =
                publicIdempotencyCache.findOrRejectConflict(OP_REGISTER, idempotencyKey, requestHash, now);
        if (replay.isPresent()) {
            return deserializeMessageKey(replay.get().bodyJson());
        }

        int publicMax = authProperties.getRateLimit().getPublicAuthMaxPer15m();
        rateLimiter.checkAndConsume("register:ip:" + normalizeIp(clientIp), publicMax, RATE_LIMIT_WINDOW, now);
        rateLimiter.checkAndConsume("register:email:" + AuthValidationRules.sha256Hex(email), publicMax, RATE_LIMIT_WINDOW, now);

        String passwordHash = passwordEncoder.encode(password);
        Optional<Account> existingOpt = accountRepository.findByEmailKey(email);
        if (existingOpt.isEmpty()) {
            Account account = new Account(
                    UUID.randomUUID(),
                    email,
                    passwordHash,
                    AccountStatus.PENDING,
                    AccountRole.CANDIDATE,
                    false,
                    null,
                    termsVersion,
                    locale,
                    null,
                    now
            );
            try {
                accountRepository.saveAndFlush(account);
                issueVerificationTokenAndOutbox(account, locale, now);
            } catch (DataIntegrityViolationException ignored) {
                // Tránh rò rỉ tài khoản khi có 2 yêu cầu đăng ký song song cùng email (TC-002)
            }
        }

        MessageKeyResponse response = new MessageKeyResponse(REGISTER_MESSAGE_KEY);
        publicIdempotencyCache.store(OP_REGISTER, idempotencyKey, requestHash, 202, serializeJson(response), now);
        return response;
    }

    @Transactional
    public MessageKeyResponse resendVerification(EmailLocaleRequest request, String rawIdempotencyKey, String clientIp) {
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
                publicIdempotencyCache.findOrRejectConflict(OP_RESEND, idempotencyKey, requestHash, now);
        if (replay.isPresent()) {
            return deserializeMessageKey(replay.get().bodyJson());
        }

        // Giới hạn tối đa 3 lần / 15 phút theo cả IP và email đã băm (T027 / AUX-001)
        int resendMax = authProperties.getRateLimit().getResendMaxPer15m();
        rateLimiter.checkAndConsume("resend:ip:" + normalizeIp(clientIp), resendMax, RATE_LIMIT_WINDOW, now);
        rateLimiter.checkAndConsume("resend:email:" + AuthValidationRules.sha256Hex(email), resendMax, RATE_LIMIT_WINDOW, now);

        accountRepository.findByEmailKey(email)
                .filter(account -> account.getStatus() == AccountStatus.PENDING)
                .ifPresent(account -> {
                    authTokenRepository.invalidateActiveByUserAndPurpose(
                            account.getId(), AuthTokenPurpose.EMAIL_VERIFICATION, now);
                    issueVerificationTokenAndOutbox(account, locale, now);
                });

        MessageKeyResponse response = new MessageKeyResponse(RESEND_MESSAGE_KEY);
        publicIdempotencyCache.store(OP_RESEND, idempotencyKey, requestHash, 202, serializeJson(response), now);
        return response;
    }

    @Transactional
    public VerificationResponse verifyEmail(VerifyEmailRequest request, String rawIdempotencyKey) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST_BODY", "request.body.malformed", List.of(), false);
        }
        AuthValidationRules.rejectUnknownFields(request.getUnknownFields());
        IdempotencyHeaderSupport.requireValidKey(rawIdempotencyKey);
        String rawToken = AuthValidationRules.requireNonBlankField(
                request.getToken(), "token", 4000, "auth.validation.token_required");

        Instant now = Instant.now();
        String tokenHash = AuthValidationRules.sha256Hex(rawToken);
        AuthToken token = authTokenRepository.findByTokenHashAndPurpose(tokenHash, AuthTokenPurpose.EMAIL_VERIFICATION)
                .orElseThrow(this::tokenGoneException);

        if (token.isConsumed() || token.isExpiredAt(now)) {
            throw tokenGoneException();
        }

        int consumed = authTokenRepository.consumeAtomically(token.getId(), now);
        if (consumed != 1) {
            throw tokenGoneException();
        }

        Account account = accountRepository.findById(token.getUserId())
                .orElseThrow(this::tokenGoneException);
        account.activateVerified(now);
        accountRepository.saveAndFlush(account);

        return new VerificationResponse(AccountStatus.ACTIVE.name());
    }

    private void issueVerificationTokenAndOutbox(Account account, String locale, Instant now) {
        String rawToken = AuthValidationRules.generateOpaqueToken();
        String tokenHash = AuthValidationRules.sha256Hex(rawToken);
        Instant expiresAt = now.plus(Duration.ofMinutes(authProperties.getVerificationTokenTtlMinutes()));

        AuthToken token = new AuthToken(
                UUID.randomUUID(),
                account.getId(),
                AuthTokenPurpose.EMAIL_VERIFICATION,
                tokenHash,
                expiresAt,
                now
        );
        authTokenRepository.saveAndFlush(token);

        String subject = "ja".equals(locale)
                ? "[IJCA] メールアドレスの確認"
                : "[IJCA] Xác minh địa chỉ email của bạn";
        String body = "ja".equals(locale)
                ? "以下の確認コードを30分以内に入力してアカウントを有効化してください。"
                : "Vui lòng dùng mã xác minh một lần trong vòng 30 phút để kích hoạt tài khoản.";
        String devPreview = authProperties.getDevOutboxEndpoint().isEnabled() ? rawToken : null;

        AuthEmailOutbox outbox = new AuthEmailOutbox(
                UUID.randomUUID(),
                account.getId(),
                account.getEmailKey(),
                locale,
                AuthTokenPurpose.EMAIL_VERIFICATION.name(),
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
                "auth.verification.token_invalid_or_expired",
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
            return new MessageKeyResponse(REGISTER_MESSAGE_KEY);
        }
    }
}
