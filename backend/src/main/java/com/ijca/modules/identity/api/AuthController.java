package com.ijca.modules.identity.api;

import com.ijca.modules.identity.application.AccountRegistrationService;
import com.ijca.modules.identity.application.PasswordResetService;
import com.ijca.modules.identity.application.SessionAuthService;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.CurrentAccountProvider;
import com.ijca.shared.security.AuthProperties;
import com.ijca.shared.security.AuthenticatedAccountPrincipal;
import com.ijca.shared.security.SecurityContextAccountProvider;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller cho nhóm AUTH (API-001..API-007, AUX-001, AUX-002; FR-AUTH-001..007).
 */
@RestController
@RequestMapping("/api/v1")
@Tag(name = "AUTH", description = "Đăng ký, xác minh email, đăng nhập/MFA quản trị, xoay vòng phiên và đặt lại mật khẩu")
@ConditionalOnProperty(name = "app.api.auth.enabled", havingValue = "true", matchIfMissing = true)
public class AuthController {

    private final AccountRegistrationService accountRegistrationService;
    private final SessionAuthService sessionAuthService;
    private final PasswordResetService passwordResetService;
    private final CurrentAccountProvider currentAccountProvider;
    private final SecurityContextAccountProvider securityContextAccountProvider;
    private final AuthProperties authProperties;

    public AuthController(
            AccountRegistrationService accountRegistrationService,
            SessionAuthService sessionAuthService,
            PasswordResetService passwordResetService,
            CurrentAccountProvider currentAccountProvider,
            SecurityContextAccountProvider securityContextAccountProvider,
            AuthProperties authProperties
    ) {
        this.accountRegistrationService = accountRegistrationService;
        this.sessionAuthService = sessionAuthService;
        this.passwordResetService = passwordResetService;
        this.currentAccountProvider = currentAccountProvider;
        this.securityContextAccountProvider = securityContextAccountProvider;
        this.authProperties = authProperties;
    }

    @PostMapping("/accounts")
    @Operation(operationId = "api_001", summary = "Đăng ký tài khoản bằng email")
    public ResponseEntity<MessageKeyResponse> registerAccount(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) RegisterAccountRequest request,
            HttpServletRequest servletRequest
    ) {
        MessageKeyResponse response = accountRegistrationService.register(
                request, idempotencyKey, extractClientIp(servletRequest));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @PostMapping("/verifications/resend")
    @Operation(operationId = "aux_001", summary = "Gửi lại thư xác minh (giới hạn 3 lần / 15 phút)")
    public ResponseEntity<MessageKeyResponse> resendVerification(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) EmailLocaleRequest request,
            HttpServletRequest servletRequest
    ) {
        MessageKeyResponse response = accountRegistrationService.resendVerification(
                request, idempotencyKey, extractClientIp(servletRequest));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @PostMapping("/verifications")
    @Operation(operationId = "api_002", summary = "Xác minh địa chỉ email bằng mã một lần")
    public ResponseEntity<VerificationResponse> verifyEmail(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) VerifyEmailRequest request
    ) {
        VerificationResponse response = accountRegistrationService.verifyEmail(request, idempotencyKey);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/sessions")
    @Operation(operationId = "api_003", summary = "Đăng nhập và xác thực MFA quản trị")
    public ResponseEntity<SessionTokenResponse> login(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestHeader(name = "User-Agent", required = false) String userAgent,
            @RequestBody(required = false) LoginRequest request,
            HttpServletRequest servletRequest
    ) {
        SessionIssueResult issued = sessionAuthService.login(
                request, idempotencyKey, userAgent, extractClientIp(servletRequest));
        return buildSessionResponse(issued);
    }

    @PostMapping("/sessions/refresh")
    @Operation(operationId = "api_004", summary = "Gia hạn AccessJWT, xoay vòng Refresh Cookie và phát hiện dùng lại")
    public ResponseEntity<SessionTokenResponse> refreshSession(
            @RequestHeader(name = "X-CSRF-Token", required = false) String csrfHeader,
            @RequestHeader(name = "Origin", required = false) String originHeader,
            HttpServletRequest servletRequest
    ) {
        String refreshCookie = extractCookie(servletRequest, authProperties.getRefresh().getCookieName());
        String csrfCookie = extractCookie(servletRequest, authProperties.getRefresh().getCsrfCookieName());
        SessionIssueResult issued = sessionAuthService.refresh(
                refreshCookie, csrfHeader, csrfCookie, originHeader);
        return buildSessionResponse(issued);
    }

    @GetMapping("/sessions")
    @Operation(operationId = "aux_002", summary = "Danh sách thiết bị và phiên đang hoạt động của chính chủ")
    public ResponseEntity<SessionListResponse> listSessions() {
        UUID ownerId = requireAuthenticatedAccountId();
        UUID currentSessionId = securityContextAccountProvider.getCurrentPrincipal()
                .map(AuthenticatedAccountPrincipal::sessionId)
                .orElse(null);
        return ResponseEntity.ok(sessionAuthService.listActiveSessions(ownerId, currentSessionId));
    }

    @DeleteMapping("/sessions/{id}")
    @Operation(operationId = "api_005", summary = "Thu hồi phiên theo UUID hoặc toàn bộ (all)")
    public ResponseEntity<Void> revokeSession(
            @PathVariable("id") String id,
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        UUID ownerId = requireAuthenticatedAccountId();
        UUID currentSessionId = securityContextAccountProvider.getCurrentPrincipal()
                .map(AuthenticatedAccountPrincipal::sessionId)
                .orElse(null);
        SessionIssueResult.RevokeSessionResult result =
                sessionAuthService.revokeSession(ownerId, currentSessionId, id, idempotencyKey);

        ResponseEntity.HeadersBuilder<?> builder = ResponseEntity.noContent();
        if (result.clearCookies()) {
            builder.header(HttpHeaders.SET_COOKIE, clearRefreshCookie().toString());
            builder.header(HttpHeaders.SET_COOKIE, clearCsrfCookie().toString());
        }
        return builder.build();
    }

    @PostMapping("/password-resets")
    @Operation(operationId = "api_006", summary = "Yêu cầu đặt lại mật khẩu")
    public ResponseEntity<MessageKeyResponse> requestPasswordReset(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) EmailLocaleRequest request,
            HttpServletRequest servletRequest
    ) {
        MessageKeyResponse response = passwordResetService.requestReset(
                request, idempotencyKey, extractClientIp(servletRequest));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @PostMapping("/password-resets/confirm")
    @Operation(operationId = "api_007", summary = "Xác nhận đặt mật khẩu mới và thu hồi mọi phiên")
    public ResponseEntity<Void> confirmPasswordReset(
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody(required = false) PasswordResetConfirmRequest request
    ) {
        passwordResetService.confirmReset(request, idempotencyKey);
        return ResponseEntity.noContent().build();
    }

    private ResponseEntity<SessionTokenResponse> buildSessionResponse(SessionIssueResult issued) {
        ResponseCookie refreshCookie = ResponseCookie.from(
                        authProperties.getRefresh().getCookieName(), issued.rawRefreshToken())
                .httpOnly(true)
                .secure(authProperties.getRefresh().isCookieSecure())
                .sameSite(authProperties.getRefresh().getCookieSameSite())
                .path("/api/v1/sessions")
                .maxAge(Duration.ofSeconds(issued.refreshMaxAgeSeconds()))
                .build();

        ResponseCookie csrfCookie = ResponseCookie.from(
                        authProperties.getRefresh().getCsrfCookieName(), issued.rawCsrfToken())
                .httpOnly(false)
                .secure(authProperties.getRefresh().isCookieSecure())
                .sameSite(authProperties.getRefresh().getCookieSameSite())
                .path("/")
                .maxAge(Duration.ofSeconds(issued.refreshMaxAgeSeconds()))
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshCookie.toString())
                .header(HttpHeaders.SET_COOKIE, csrfCookie.toString())
                .header("X-CSRF-Token", issued.rawCsrfToken())
                .body(issued.body());
    }

    private ResponseCookie clearRefreshCookie() {
        return ResponseCookie.from(authProperties.getRefresh().getCookieName(), "")
                .httpOnly(true)
                .secure(authProperties.getRefresh().isCookieSecure())
                .sameSite(authProperties.getRefresh().getCookieSameSite())
                .path("/api/v1/sessions")
                .maxAge(Duration.ZERO)
                .build();
    }

    private ResponseCookie clearCsrfCookie() {
        return ResponseCookie.from(authProperties.getRefresh().getCsrfCookieName(), "")
                .httpOnly(false)
                .secure(authProperties.getRefresh().isCookieSecure())
                .sameSite(authProperties.getRefresh().getCookieSameSite())
                .path("/")
                .maxAge(Duration.ZERO)
                .build();
    }

    private UUID requireAuthenticatedAccountId() {
        return currentAccountProvider.getCurrentAccountId()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "UNAUTHORIZED",
                        "auth.required",
                        List.of(),
                        false
                ));
    }

    private String extractCookie(HttpServletRequest request, String name) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (name.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }
}
