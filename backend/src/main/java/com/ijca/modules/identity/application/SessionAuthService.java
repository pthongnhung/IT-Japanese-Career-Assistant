package com.ijca.modules.identity.application;

import com.ijca.modules.identity.api.AuthSessionValidationPort;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdempotencyStoreCommand;
import com.ijca.modules.identity.api.LoginRequest;
import com.ijca.modules.identity.api.SessionIssueResult;
import com.ijca.modules.identity.api.SessionListResponse;
import com.ijca.modules.identity.api.SessionTokenResponse;
import com.ijca.modules.identity.api.StoredIdempotencyResponse;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.domain.AuthMfaUsedOtp;
import com.ijca.modules.identity.domain.AuthRefreshToken;
import com.ijca.modules.identity.domain.AuthSession;
import com.ijca.modules.identity.domain.AuthValidationRules;
import com.ijca.modules.identity.domain.TotpVerifier;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.AuthMfaUsedOtpRepository;
import com.ijca.modules.identity.infrastructure.AuthRefreshTokenRepository;
import com.ijca.modules.identity.infrastructure.AuthSessionRepository;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import com.ijca.shared.security.AuthProperties;
import com.ijca.shared.security.JwtTokenProvider;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Dịch vụ đăng nhập, MFA quản trị, xoay vòng Refresh Token phát hiện dùng lại, xem & thu hồi phiên
 * (API-003, API-004, AUX-002, API-005; FR-AUTH-003..005).
 */
@Service
public class SessionAuthService implements AuthSessionValidationPort {

    private static final String OP_REVOKE_PREFIX = "API-005:DELETE:/api/v1/sessions/";
    private static final Duration RATE_LIMIT_WINDOW = Duration.ofMinutes(15);
    private static final String DUMMY_BCRYPT =
            "$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5E2p9x5Z2K3J8bC5kQ2y9rR8xY6eW";

    private final AccountRepository accountRepository;
    private final AuthSessionRepository authSessionRepository;
    private final AuthRefreshTokenRepository authRefreshTokenRepository;
    private final AuthMfaUsedOtpRepository authMfaUsedOtpRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthProperties authProperties;
    private final InMemoryAuthRateLimiter rateLimiter;
    private final IdempotencyPort idempotencyPort;
    private final TransactionTemplate requiresNewTx;
    private final List<String> allowedOrigins;

    public SessionAuthService(
            AccountRepository accountRepository,
            AuthSessionRepository authSessionRepository,
            AuthRefreshTokenRepository authRefreshTokenRepository,
            AuthMfaUsedOtpRepository authMfaUsedOtpRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenProvider jwtTokenProvider,
            AuthProperties authProperties,
            InMemoryAuthRateLimiter rateLimiter,
            IdempotencyPort idempotencyPort,
            PlatformTransactionManager transactionManager,
            @Value("${app.cors.allowed-origins:http://localhost:5173}") String origins
    ) {
        this.accountRepository = accountRepository;
        this.authSessionRepository = authSessionRepository;
        this.authRefreshTokenRepository = authRefreshTokenRepository;
        this.authMfaUsedOtpRepository = authMfaUsedOtpRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.authProperties = authProperties;
        this.rateLimiter = rateLimiter;
        this.idempotencyPort = idempotencyPort;
        this.requiresNewTx = new TransactionTemplate(transactionManager);
        this.requiresNewTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.allowedOrigins = Arrays.stream(origins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }

    @Transactional
    public SessionIssueResult login(LoginRequest request, String rawIdempotencyKey, String userAgent, String clientIp) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST_BODY", "request.body.malformed", List.of(), false);
        }
        AuthValidationRules.rejectUnknownFields(request.getUnknownFields());
        IdempotencyHeaderSupport.requireValidKey(rawIdempotencyKey);
        String email = AuthValidationRules.requireValidEmail(request.getEmail());
        String password = AuthValidationRules.requireValidPassword(request.getPassword());
        String otp = AuthValidationRules.validateOptionalOtp(request.getOtp());

        Instant now = Instant.now();
        int maxAttempts = authProperties.getRateLimit().getPublicAuthMaxPer15m();
        rateLimiter.checkAndConsume("login:ip:" + normalizeIp(clientIp), maxAttempts, RATE_LIMIT_WINDOW, now);
        rateLimiter.checkAndConsume("login:email:" + AuthValidationRules.sha256Hex(email), maxAttempts, RATE_LIMIT_WINDOW, now);

        Account account = accountRepository.findByEmailKey(email).orElse(null);
        if (account == null) {
            passwordEncoder.matches(password, DUMMY_BCRYPT);
            throw invalidCredentials();
        }
        if (!passwordEncoder.matches(password, account.getPasswordHash())) {
            throw invalidCredentials();
        }
        if (account.getStatus() == AccountStatus.PENDING) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "EMAIL_NOT_VERIFIED",
                    "auth.login.email_not_verified",
                    List.of("email"),
                    false
            );
        }
        if (account.getStatus() != AccountStatus.ACTIVE) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ACCOUNT_INACTIVE",
                    "auth.login.account_inactive",
                    List.of(),
                    false
            );
        }

        if (account.requiresMfa()) {
            verifyAdminTotpOrThrow(account, otp, now);
        }

        UUID sessionId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        String rawRefreshToken = AuthValidationRules.generateOpaqueToken();
        String rawCsrfToken = AuthValidationRules.generateOpaqueToken();
        long refreshTtlSeconds = Duration.ofDays(authProperties.getRefresh().getTtlDays()).getSeconds();
        Instant absoluteExpiresAt = now.plusSeconds(refreshTtlSeconds);

        AuthSession session = new AuthSession(
                sessionId,
                account.getId(),
                familyId,
                extractDeviceLabel(userAgent),
                AuthValidationRules.sha256Hex(normalizeIp(clientIp)),
                AuthValidationRules.sha256Hex(rawCsrfToken),
                now,
                absoluteExpiresAt
        );
        authSessionRepository.saveAndFlush(session);

        AuthRefreshToken refreshToken = new AuthRefreshToken(
                UUID.randomUUID(),
                sessionId,
                account.getId(),
                familyId,
                AuthValidationRules.sha256Hex(rawRefreshToken),
                absoluteExpiresAt,
                now
        );
        authRefreshTokenRepository.saveAndFlush(refreshToken);

        String accessToken = jwtTokenProvider.issueAccessToken(
                account.getId(),
                sessionId,
                account.getRole().name(),
                now
        );

        SessionTokenResponse body = new SessionTokenResponse(
                accessToken,
                jwtTokenProvider.getAccessTokenTtlSeconds(),
                sessionId,
                rawCsrfToken,
                account.getRole().name()
        );
        return new SessionIssueResult(body, rawRefreshToken, rawCsrfToken, refreshTtlSeconds);
    }

    @Transactional
    public SessionIssueResult refresh(
            String rawRefreshCookie,
            String csrfHeader,
            String csrfCookie,
            String originHeader
    ) {
        validateOrigin(originHeader);
        if (rawRefreshCookie == null || rawRefreshCookie.isBlank()) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "MISSING_REFRESH_TOKEN",
                    "auth.refresh.token_missing",
                    List.of(),
                    false
            );
        }
        if (csrfHeader == null || csrfHeader.isBlank()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "INVALID_CSRF_TOKEN",
                    "auth.refresh.csrf_invalid",
                    List.of("X-CSRF-Token"),
                    false
            );
        }
        if (csrfCookie != null && !csrfCookie.isBlank() && !csrfHeader.equals(csrfCookie)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "INVALID_CSRF_TOKEN",
                    "auth.refresh.csrf_invalid",
                    List.of("X-CSRF-Token"),
                    false
            );
        }

        Instant now = Instant.now();
        String tokenHash = AuthValidationRules.sha256Hex(rawRefreshCookie);
        AuthRefreshToken currentToken = authRefreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "INVALID_REFRESH_TOKEN",
                        "auth.refresh.token_invalid",
                        List.of(),
                        false
                ));

        // Phát hiện dùng lại refresh token đã xoay vòng hoặc đã thu hồi -> thu hồi toàn bộ họ phiên (TC-008)
        if (currentToken.isRotated() || currentToken.isRevoked()) {
            revokeFamilyCommitted(currentToken.getFamilyId(), "REFRESH_REUSE_DETECTED", now);
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "REFRESH_TOKEN_REUSE_DETECTED",
                    "auth.refresh.reuse_detected",
                    List.of(),
                    false
            );
        }

        AuthSession session = authSessionRepository
                .findByIdAndUserId(currentToken.getSessionId(), currentToken.getUserId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "SESSION_REVOKED",
                        "auth.session.revoked",
                        List.of(),
                        false
                ));

        if (!session.isActiveAt(now) || currentToken.isExpiredAt(now)) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "SESSION_EXPIRED",
                    "auth.session.expired",
                    List.of(),
                    false
            );
        }

        String providedCsrfHash = AuthValidationRules.sha256Hex(csrfHeader);
        if (!session.getCsrfTokenHash().equals(providedCsrfHash)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "INVALID_CSRF_TOKEN",
                    "auth.refresh.csrf_invalid",
                    List.of("X-CSRF-Token"),
                    false
            );
        }

        Account account = accountRepository.findById(session.getUserId())
                .filter(acc -> acc.getStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "ACCOUNT_INACTIVE",
                        "auth.login.account_inactive",
                        List.of(),
                        false
                ));

        // Xoay vòng refresh token + CSRF, giữ nguyên absoluteExpiresAt (tối đa 30 ngày, không kéo dài vô hạn)
        String nextRawRefresh = AuthValidationRules.generateOpaqueToken();
        String nextRawCsrf = AuthValidationRules.generateOpaqueToken();
        UUID nextRefreshId = UUID.randomUUID();

        AuthRefreshToken nextToken = new AuthRefreshToken(
                nextRefreshId,
                session.getId(),
                session.getUserId(),
                session.getFamilyId(),
                AuthValidationRules.sha256Hex(nextRawRefresh),
                session.getAbsoluteExpiresAt(),
                now
        );
        authRefreshTokenRepository.saveAndFlush(nextToken);

        currentToken.markRotated(nextRefreshId, now);
        authRefreshTokenRepository.saveAndFlush(currentToken);

        session.touchAndRotateCsrf(AuthValidationRules.sha256Hex(nextRawCsrf), now);
        authSessionRepository.saveAndFlush(session);

        String accessToken = jwtTokenProvider.issueAccessToken(
                account.getId(),
                session.getId(),
                account.getRole().name(),
                now
        );
        long remainingSeconds = Math.max(1L, Duration.between(now, session.getAbsoluteExpiresAt()).getSeconds());
        SessionTokenResponse body = new SessionTokenResponse(
                accessToken,
                jwtTokenProvider.getAccessTokenTtlSeconds(),
                session.getId(),
                nextRawCsrf,
                account.getRole().name()
        );
        return new SessionIssueResult(body, nextRawRefresh, nextRawCsrf, remainingSeconds);
    }

    @Transactional(readOnly = true)
    public SessionListResponse listActiveSessions(UUID ownerId, UUID currentSessionId) {
        Instant now = Instant.now();
        List<SessionListResponse.SessionItemView> items = authSessionRepository
                .findByUserIdAndRevokedAtIsNullOrderByLastActiveAtDesc(ownerId)
                .stream()
                .filter(session -> session.isActiveAt(now))
                .limit(100)
                .map(session -> new SessionListResponse.SessionItemView(
                        session.getId(),
                        session.getDeviceInfo(),
                        session.getCreatedAt(),
                        session.getLastActiveAt(),
                        session.getAbsoluteExpiresAt(),
                        currentSessionId != null && currentSessionId.equals(session.getId())
                ))
                .toList();
        return new SessionListResponse(items, null);
    }

    @Transactional
    public SessionIssueResult.RevokeSessionResult revokeSession(
            UUID ownerId,
            UUID currentSessionId,
            String idOrAll,
            String rawIdempotencyKey
    ) {
        String idempotencyKey = IdempotencyHeaderSupport.requireValidKey(rawIdempotencyKey);
        if (idOrAll == null || idOrAll.isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", "request.parameter.invalid", List.of("id"), false);
        }
        String normalizedTarget = idOrAll.trim();
        Instant now = Instant.now();
        String operation = OP_REVOKE_PREFIX + normalizedTarget;
        String requestHash = IdempotencyHeaderSupport.sha256Canonical(ownerId.toString(), normalizedTarget);

        Optional<StoredIdempotencyResponse> replay = idempotencyPort.findReplayOrRejectConflict(
                ownerId, operation, idempotencyKey, requestHash, now);
        if (replay.isPresent()) {
            boolean clear = "all".equals(normalizedTarget)
                    || (currentSessionId != null && currentSessionId.toString().equals(normalizedTarget));
            return new SessionIssueResult.RevokeSessionResult(clear);
        }

        boolean clearCookies;
        if ("all".equals(normalizedTarget)) {
            authSessionRepository.revokeAllForUser(ownerId, "USER_LOGOUT_ALL", now);
            authRefreshTokenRepository.revokeAllForUser(ownerId, now);
            clearCookies = true;
        } else {
            UUID targetSessionId;
            try {
                targetSessionId = UUID.fromString(normalizedTarget);
            } catch (IllegalArgumentException ex) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_PARAMETER",
                        "request.parameter.invalid",
                        List.of("id"),
                        false
                );
            }

            // BR-004 / TC-010: phiên thuộc người khác hoặc không tồn tại đều trả 404
            AuthSession target = authSessionRepository.findByIdAndUserId(targetSessionId, ownerId)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.NOT_FOUND,
                            "SESSION_NOT_FOUND",
                            "auth.session.not_found",
                            List.of("id"),
                            false
                    ));
            target.revoke("USER_REVOKED", now);
            authSessionRepository.saveAndFlush(target);
            authRefreshTokenRepository.revokeBySessionId(targetSessionId, now);
            clearCookies = currentSessionId != null && currentSessionId.equals(targetSessionId);
        }

        idempotencyPort.storeRecord(new IdempotencyStoreCommand(
                ownerId,
                operation,
                idempotencyKey,
                requestHash,
                204,
                null,
                "{}",
                now
        ));
        return new SessionIssueResult.RevokeSessionResult(clearCookies);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isSessionActive(UUID accountId, UUID sessionId) {
        if (accountId == null || sessionId == null) {
            return false;
        }
        return authSessionRepository.existsByIdAndUserIdAndRevokedAtIsNullAndAbsoluteExpiresAtAfter(
                sessionId, accountId, Instant.now());
    }

    private void revokeFamilyCommitted(UUID familyId, String reason, Instant now) {
        requiresNewTx.executeWithoutResult(status -> {
            authSessionRepository.revokeFamily(familyId, reason, now);
            authRefreshTokenRepository.revokeByFamilyId(familyId, now);
        });
    }

    private void verifyAdminTotpOrThrow(Account account, String otp, Instant now) {
        if (otp == null || otp.isBlank()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "MFA_REQUIRED",
                    "auth.mfa.required",
                    List.of("otp"),
                    false
            );
        }
        if (account.getMfaSecretEncrypted() == null || account.getMfaSecretEncrypted().isBlank()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "MFA_NOT_CONFIGURED",
                    "auth.mfa.not_configured",
                    List.of("otp"),
                    false
            );
        }
        OptionalLong matchedStep = TotpVerifier.verifyAndMatchStep(account.getMfaSecretEncrypted(), otp, now);
        if (matchedStep.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "INVALID_OTP",
                    "auth.mfa.invalid_otp",
                    List.of("otp"),
                    false
            );
        }
        String otpHash = AuthValidationRules.sha256Hex(otp);
        long step = matchedStep.getAsLong();
        if (authMfaUsedOtpRepository.existsByUserIdAndOtpHashAndTimeStep(account.getId(), otpHash, step)) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "OTP_ALREADY_USED",
                    "auth.mfa.otp_already_used",
                    List.of("otp"),
                    false
            );
        }
        try {
            authMfaUsedOtpRepository.saveAndFlush(new AuthMfaUsedOtp(
                    UUID.randomUUID(), account.getId(), otpHash, step, now));
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "OTP_ALREADY_USED",
                    "auth.mfa.otp_already_used",
                    List.of("otp"),
                    false
            );
        }
    }

    private void validateOrigin(String originHeader) {
        if (originHeader == null || originHeader.isBlank() || !allowedOrigins.contains(originHeader.trim())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "INVALID_ORIGIN",
                    "auth.refresh.origin_not_allowed",
                    List.of("Origin"),
                    false
            );
        }
    }

    private ApiException invalidCredentials() {
        return new ApiException(
                HttpStatus.UNAUTHORIZED,
                "INVALID_CREDENTIALS",
                "auth.login.invalid_credentials",
                List.of(),
                false
        );
    }

    private String normalizeIp(String ip) {
        return (ip == null || ip.isBlank()) ? "unknown" : ip.trim();
    }

    private String extractDeviceLabel(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) {
            return "Web Browser";
        }
        String trimmed = userAgent.trim();
        return trimmed.length() > 160 ? trimmed.substring(0, 160) : trimmed;
    }
}
