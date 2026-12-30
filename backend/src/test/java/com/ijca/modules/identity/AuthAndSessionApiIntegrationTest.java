package com.ijca.modules.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.identity.application.InMemoryAuthRateLimiter;
import com.ijca.modules.identity.application.PublicIdempotencyCache;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountRole;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.domain.AuthToken;
import com.ijca.modules.identity.domain.AuthTokenPurpose;
import com.ijca.modules.identity.domain.AuthValidationRules;
import com.ijca.modules.identity.domain.TotpVerifier;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.AuthEmailOutboxRepository;
import com.ijca.modules.identity.infrastructure.AuthTokenRepository;
import com.ijca.shared.security.AuthProperties;
import com.ijca.support.PostgresContainerSupport;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Kiểm thử tích hợp đầy đủ cho nhóm xác thực & phiên Sprint S1 (TC-001..TC-014, TC-132)
 * chạy trên PostgreSQL 16 Testcontainers cô lập với Spring Security & JWT thật.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.auth.dev-outbox-endpoint.enabled=true",
        "app.auth.refresh.cookie-secure=true",
        "app.cors.allowed-origins=http://localhost:5173"
})
class AuthAndSessionApiIntegrationTest extends PostgresContainerSupport {

    private static final String ALLOWED_ORIGIN = "http://localhost:5173";
    private static final String ADMIN_TOTP_SECRET = "JBSWY3DPEHPK3PXP";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private AuthTokenRepository authTokenRepository;

    @Autowired
    private AuthEmailOutboxRepository outboxRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AuthProperties authProperties;

    @Autowired
    private InMemoryAuthRateLimiter rateLimiter;

    @Autowired
    private PublicIdempotencyCache publicIdempotencyCache;

    @BeforeEach
    void setUp() {
        cleanTestTables();
    }

    @AfterEach
    void tearDown() {
        cleanTestTables();
    }

    private void cleanTestTables() {
        assertConnectedToIsolatedTestContainer(dataSource, jdbcTemplate);
        jdbcTemplate.execute("TRUNCATE TABLE account CASCADE");
        rateLimiter.reset();
        publicIdempotencyCache.reset();
    }

    @Test
    void tc001AndTc002_registerNewAndDuplicateEmailReturnIdentical202WithoutDuplicateAccount() throws Exception {
        String email = "candidate.tc001@example.invalid";
        String body = """
                {
                  "email": "%s",
                  "password": "StrongPassword123!",
                  "locale": "vi",
                  "termsVersion": "2026-01"
                }
                """.formatted(email);

        MvcResult first = mockMvc.perform(post("/api/v1/accounts")
                        .header("Idempotency-Key", newKey("reg-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.messageKey").value("auth.register.check_inbox"))
                .andReturn();

        MvcResult duplicate = mockMvc.perform(post("/api/v1/accounts")
                        .header("Idempotency-Key", newKey("reg-2"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.messageKey").value("auth.register.check_inbox"))
                .andReturn();

        assertThat(duplicate.getResponse().getContentAsString())
                .isEqualTo(first.getResponse().getContentAsString());

        assertThat(accountRepository.findAll()).hasSize(1);
        Account saved = accountRepository.findByEmailKey(email).orElseThrow();
        assertThat(saved.getStatus()).isEqualTo(AccountStatus.PENDING);
        assertThat(saved.getPasswordHash()).doesNotContain("StrongPassword123!");
        assertThat(passwordEncoder.matches("StrongPassword123!", saved.getPasswordHash())).isTrue();

        // Extra unknown field -> 422
        mockMvc.perform(post("/api/v1/accounts")
                        .header("Idempotency-Key", newKey("reg-extra"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "extra@example.invalid",
                                  "password": "StrongPassword123!",
                                  "locale": "vi",
                                  "termsVersion": "2026-01",
                                  "role": "ADMIN"
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNKNOWN_FIELDS_NOT_ALLOWED"));
    }

    @Test
    void aux001_resendVerificationRateLimitedAfter3RequestsIn15Minutes() throws Exception {
        String email = "resend.user@example.invalid";
        registerAccount(email, "StrongPassword123!", "ja");

        for (int i = 1; i <= 3; i++) {
            mockMvc.perform(post("/api/v1/verifications/resend")
                            .header("Idempotency-Key", newKey("resend-" + i))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "email": "%s", "locale": "ja" }
                                    """.formatted(email)))
                    .andExpect(status().isAccepted())
                    .andExpect(jsonPath("$.messageKey").value("auth.verification.resent"));
        }

        // 4th attempt within 15 minutes -> 429
        mockMvc.perform(post("/api/v1/verifications/resend")
                        .header("Idempotency-Key", newKey("resend-4"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "locale": "ja" }
                                """.formatted(email)))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
    }

    @Test
    void tc003AndTc004_verifyEmailSingleUseConcurrentAndExpiredTokenReturn410() throws Exception {
        String email = "verify.tc003@example.invalid";
        registerAccount(email, "StrongPassword123!", "vi");
        String token = fetchLatestOutboxToken(email, "EMAIL_VERIFICATION");

        // Concurrent verify: exactly 1 succeeds (200 ACTIVE, no login token/cookie), 1 gets 410 Gone
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Callable<MvcResult> verifyCall = () -> mockMvc.perform(post("/api/v1/verifications")
                            .header("Idempotency-Key", newKey("verify-conc"))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    { "token": "%s" }
                                    """.formatted(token)))
                    .andReturn();

            Future<MvcResult> f1 = pool.submit(verifyCall);
            Future<MvcResult> f2 = pool.submit(verifyCall);
            MvcResult r1 = f1.get();
            MvcResult r2 = f2.get();

            List<Integer> statuses = List.of(r1.getResponse().getStatus(), r2.getResponse().getStatus());
            assertThat(statuses).containsExactlyInAnyOrder(200, 410);

            MvcResult ok = r1.getResponse().getStatus() == 200 ? r1 : r2;
            JsonNode okJson = objectMapper.readTree(ok.getResponse().getContentAsString());
            assertThat(okJson.get("state").asText()).isEqualTo("ACTIVE");
            assertThat(okJson.has("accessToken")).isFalse();
            assertThat(ok.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();
        } finally {
            pool.shutdownNow();
        }

        // Subsequent reuse -> 410 Gone
        mockMvc.perform(post("/api/v1/verifications")
                        .header("Idempotency-Key", newKey("verify-reuse"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(token)))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED_OR_USED"));

        // Expired token (>30m) -> 410 Gone
        String expiredEmail = "expired.verify@example.invalid";
        registerAccount(expiredEmail, "StrongPassword123!", "vi");
        Account expiredAccount = accountRepository.findByEmailKey(expiredEmail).orElseThrow();
        String rawExpired = "expired-token-" + UUID.randomUUID();
        authTokenRepository.saveAndFlush(new AuthToken(
                UUID.randomUUID(),
                expiredAccount.getId(),
                AuthTokenPurpose.EMAIL_VERIFICATION,
                AuthValidationRules.sha256Hex(rawExpired),
                Instant.now().minus(Duration.ofMinutes(31)),
                Instant.now().minus(Duration.ofMinutes(61))
        ));

        mockMvc.perform(post("/api/v1/verifications")
                        .header("Idempotency-Key", newKey("verify-exp"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(rawExpired)))
                .andExpect(status().isGone())
                .andExpect(jsonPath("$.code").value("TOKEN_EXPIRED_OR_USED"));
    }

    @Test
    void tc005AndTc006_candidateLoginAndAdminMfaStrictEnforcement() throws Exception {
        String email = "candidate.tc005@example.invalid";
        registerAccount(email, "StrongPassword123!", "vi");

        // Unverified account cannot login -> 403
        mockMvc.perform(post("/api/v1/sessions")
                        .header("Idempotency-Key", newKey("login-unverified"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "StrongPassword123!" }
                                """.formatted(email)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

        verifyAccount(email);

        // Verified candidate login -> 200 + expiresIn=600 + HttpOnly/Secure/SameSite=Strict cookie
        MvcResult loginResult = mockMvc.perform(post("/api/v1/sessions")
                        .header("Idempotency-Key", newKey("login-ok"))
                        .header("User-Agent", "Chrome/Windows-11")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "StrongPassword123!" }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(600))
                .andExpect(jsonPath("$.sessionId").isNotEmpty())
                .andExpect(jsonPath("$.csrfToken").isNotEmpty())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("IJCA_REFRESH=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Secure")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Strict")))
                .andReturn();

        assertThat(loginResult.getResponse().getHeader("X-CSRF-Token")).isNotBlank();

        // TC-006: Admin account requires valid one-time 6-digit TOTP OTP
        String adminEmail = "admin.tc006@example.invalid";
        Account admin = new Account(
                UUID.randomUUID(),
                adminEmail,
                passwordEncoder.encode("AdminStrongPass123!"),
                AccountStatus.ACTIVE,
                AccountRole.ADMIN,
                true,
                ADMIN_TOTP_SECRET,
                "2026-01",
                "vi",
                Instant.now(),
                Instant.now()
        );
        accountRepository.saveAndFlush(admin);

        // Missing OTP -> 403 MFA_REQUIRED, zero cookie/token
        MvcResult missingOtp = mockMvc.perform(post("/api/v1/sessions")
                        .header("Idempotency-Key", newKey("admin-no-otp"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "AdminStrongPass123!" }
                                """.formatted(adminEmail)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MFA_REQUIRED"))
                .andReturn();
        assertThat(missingOtp.getResponse().getHeaders(HttpHeaders.SET_COOKIE)).isEmpty();

        // Invalid OTP -> 401 INVALID_OTP
        mockMvc.perform(post("/api/v1/sessions")
                        .header("Idempotency-Key", newKey("admin-bad-otp"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "AdminStrongPass123!", "otp": "000000" }
                                """.formatted(adminEmail)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_OTP"));

        // Valid TOTP OTP -> 200
        String validOtp = TotpVerifier.generateCode(ADMIN_TOTP_SECRET, Instant.now());
        mockMvc.perform(post("/api/v1/sessions")
                        .header("Idempotency-Key", newKey("admin-ok-otp"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "AdminStrongPass123!", "otp": "%s" }
                                """.formatted(adminEmail, validOtp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        // Replay same OTP -> 401 OTP_ALREADY_USED
        mockMvc.perform(post("/api/v1/sessions")
                        .header("Idempotency-Key", newKey("admin-replay-otp"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "AdminStrongPass123!", "otp": "%s" }
                                """.formatted(adminEmail, validOtp)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("OTP_ALREADY_USED"));
    }

    @Test
    void tc007AndTc008_refreshRotationCsrfOriginCheckAndReuseRevokesEntireFamily() throws Exception {
        String email = "refresh.tc007@example.invalid";
        registerAccount(email, "StrongPassword123!", "vi");
        verifyAccount(email);

        SessionBundle initial = loginUser(email, "StrongPassword123!");

        // Disallowed Origin blocked at Spring CORS layer -> 403
        mockMvc.perform(post("/api/v1/sessions/refresh")
                        .header("Origin", "https://evil.example.invalid")
                        .header("X-CSRF-Token", initial.csrfToken())
                        .cookie(new Cookie("IJCA_REFRESH", initial.refreshCookie())))
                .andExpect(status().isForbidden());

        // Missing Origin rejected by service -> 403 INVALID_ORIGIN (application/problem+json)
        mockMvc.perform(post("/api/v1/sessions/refresh")
                        .header("X-CSRF-Token", initial.csrfToken())
                        .cookie(new Cookie("IJCA_REFRESH", initial.refreshCookie())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVALID_ORIGIN"));

        // Wrong CSRF -> 403
        mockMvc.perform(post("/api/v1/sessions/refresh")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("X-CSRF-Token", "wrong-csrf-token")
                        .cookie(new Cookie("IJCA_REFRESH", initial.refreshCookie())))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("INVALID_CSRF_TOKEN"));

        // TC-007: Valid refresh rotates R1 -> R2 and issues new AccessJWT
        MvcResult refreshResult = mockMvc.perform(post("/api/v1/sessions/refresh")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("X-CSRF-Token", initial.csrfToken())
                        .cookie(
                                new Cookie("IJCA_REFRESH", initial.refreshCookie()),
                                new Cookie("IJCA_CSRF", initial.csrfToken())
                        ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.expiresIn").value(600))
                .andExpect(jsonPath("$.sessionId").value(initial.sessionId().toString()))
                .andReturn();

        SessionBundle rotated = extractSessionBundle(refreshResult);
        assertThat(rotated.refreshCookie()).isNotEqualTo(initial.refreshCookie());
        assertThat(rotated.accessToken()).isNotEqualTo(initial.accessToken());

        // TC-008: Reusing old rotated refresh token R1 revokes ENTIRE family (committed in DB!)
        mockMvc.perform(post("/api/v1/sessions/refresh")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("X-CSRF-Token", rotated.csrfToken())
                        .cookie(new Cookie("IJCA_REFRESH", initial.refreshCookie())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REUSE_DETECTED"));

        // New R2 is ALSO revoked now
        mockMvc.perform(post("/api/v1/sessions/refresh")
                        .header("Origin", ALLOWED_ORIGIN)
                        .header("X-CSRF-Token", rotated.csrfToken())
                        .cookie(new Cookie("IJCA_REFRESH", rotated.refreshCookie())))
                .andExpect(status().isUnauthorized());

        // AccessJWT belonging to revoked session immediately returns 401 SESSION_REVOKED
        mockMvc.perform(get("/api/v1/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rotated.accessToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("SESSION_REVOKED"));
    }

    @Test
    void tc009AndTc010_listSessionsRevokeOwnAndRejectOtherUsersSessionWith404() throws Exception {
        String userA = "user.a.tc009@example.invalid";
        String userB = "user.b.tc010@example.invalid";
        registerAccount(userA, "StrongPassword123!", "vi");
        registerAccount(userB, "StrongPassword123!", "vi");
        verifyAccount(userA);
        verifyAccount(userB);

        SessionBundle aDevice1 = loginUser(userA, "StrongPassword123!");
        SessionBundle aDevice2 = loginUser(userA, "StrongPassword123!");
        SessionBundle bDevice1 = loginUser(userB, "StrongPassword123!");

        // AUX-002: User A sees only own 2 sessions
        mockMvc.perform(get("/api/v1/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aDevice1.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(2));

        // TC-010 (BR-004): User A cannot revoke User B's session -> 404 NOT_FOUND
        mockMvc.perform(delete("/api/v1/sessions/" + bDevice1.sessionId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aDevice1.accessToken())
                        .header("Idempotency-Key", newKey("revoke-other")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("SESSION_NOT_FOUND"));

        // User B's session remains active
        mockMvc.perform(get("/api/v1/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + bDevice1.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1));

        // TC-009: User A revokes device 2 -> 204, device 2 JWT immediately fails with 401
        mockMvc.perform(delete("/api/v1/sessions/" + aDevice2.sessionId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aDevice1.accessToken())
                        .header("Idempotency-Key", newKey("revoke-dev2")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aDevice2.accessToken()))
                .andExpect(status().isUnauthorized());

        // Revoke all -> 204 + clears cookies + invalidates device 1
        mockMvc.perform(delete("/api/v1/sessions/all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aDevice1.accessToken())
                        .header("Idempotency-Key", newKey("revoke-all")))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        mockMvc.perform(get("/api/v1/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aDevice1.accessToken()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tc011ToTc014_passwordResetIdentical202RevokesAllSessionsAndRejectsExpiredOrSamePassword() throws Exception {
        String email = "reset.tc011@example.invalid";
        registerAccount(email, "InitialPassword123!", "vi");
        verifyAccount(email);
        SessionBundle session1 = loginUser(email, "InitialPassword123!");
        SessionBundle session2 = loginUser(email, "InitialPassword123!");

        // TC-011 & TC-012: Identical 202 for existing and non-existing emails
        MvcResult existingRes = mockMvc.perform(post("/api/v1/password-resets")
                        .header("Idempotency-Key", newKey("reset-req-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "locale": "vi" }
                                """.formatted(email)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.messageKey").value("auth.password_reset.check_inbox"))
                .andReturn();

        MvcResult missingRes = mockMvc.perform(post("/api/v1/password-resets")
                        .header("Idempotency-Key", newKey("reset-req-2"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "ghost.user@example.invalid", "locale": "vi" }
                                """))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.messageKey").value("auth.password_reset.check_inbox"))
                .andReturn();

        assertThat(missingRes.getResponse().getContentAsString())
                .isEqualTo(existingRes.getResponse().getContentAsString());

        String resetToken = fetchLatestOutboxToken(email, "PASSWORD_RESET");

        // Same password as current -> 422 without consuming token
        mockMvc.perform(post("/api/v1/password-resets/confirm")
                        .header("Idempotency-Key", newKey("reset-same"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s", "password": "InitialPassword123!" }
                                """.formatted(resetToken)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PASSWORD_SAME_AS_CURRENT"));

        // TC-013: Confirm new password -> 204 and revokes ALL active sessions
        mockMvc.perform(post("/api/v1/password-resets/confirm")
                        .header("Idempotency-Key", newKey("reset-ok"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s", "password": "BrandNewPassword456!" }
                                """.formatted(resetToken)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session1.accessToken()))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/sessions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + session2.accessToken()))
                .andExpect(status().isUnauthorized());

        // Old password fails, new password succeeds
        mockMvc.perform(post("/api/v1/sessions")
                        .header("Idempotency-Key", newKey("login-old-pw"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "InitialPassword123!" }
                                """.formatted(email)))
                .andExpect(status().isUnauthorized());

        SessionBundle afterReset = loginUser(email, "BrandNewPassword456!");
        assertThat(afterReset.accessToken()).isNotBlank();

        // TC-014: Reused or expired reset token (>15m) -> 410 Gone, password hash unchanged
        Account accBefore = accountRepository.findByEmailKey(email).orElseThrow();
        String hashBefore = accBefore.getPasswordHash();

        mockMvc.perform(post("/api/v1/password-resets/confirm")
                        .header("Idempotency-Key", newKey("reset-reuse"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s", "password": "AnotherPassword789!" }
                                """.formatted(resetToken)))
                .andExpect(status().isGone());

        String expiredResetRaw = "expired-reset-" + UUID.randomUUID();
        authTokenRepository.saveAndFlush(new AuthToken(
                UUID.randomUUID(),
                accBefore.getId(),
                AuthTokenPurpose.PASSWORD_RESET,
                AuthValidationRules.sha256Hex(expiredResetRaw),
                Instant.now().minus(Duration.ofMinutes(16)),
                Instant.now().minus(Duration.ofMinutes(31))
        ));

        mockMvc.perform(post("/api/v1/password-resets/confirm")
                        .header("Idempotency-Key", newKey("reset-exp"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s", "password": "AnotherPassword789!" }
                                """.formatted(expiredResetRaw)))
                .andExpect(status().isGone());

        assertThat(accountRepository.findByEmailKey(email).orElseThrow().getPasswordHash())
                .isEqualTo(hashBefore);
    }

    @Test
    void tc132_fiftyInvalidTamperedExpiredAndRevokedJwtVectorsAllRejectedWith401() throws Exception {
        String email = "jwt.tc132@example.invalid";
        registerAccount(email, "StrongPassword123!", "vi");
        verifyAccount(email);
        SessionBundle valid = loginUser(email, "StrongPassword123!");
        Account account = accountRepository.findByEmailKey(email).orElseThrow();
        byte[] realSecret = authProperties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8);
        byte[] wrongSecret = "wrong-secret-key-at-least-32-bytes-long-0000".getBytes(StandardCharsets.UTF_8);

        int testedVectors = 0;
        // 1..10: Wrong signature with different secrets
        for (int i = 0; i < 10; i++) {
            String token = signJwt(wrongSecret, authProperties.getJwt().getIssuer(),
                    authProperties.getJwt().getAudience(), account.getId().toString(),
                    valid.sessionId().toString(), "CANDIDATE", Instant.now().plusSeconds(300));
            assertRejected401("Bearer " + token);
            testedVectors++;
        }
        // 11..20: Expired tokens (-1s .. -600s)
        for (int i = 1; i <= 10; i++) {
            String token = signJwt(realSecret, authProperties.getJwt().getIssuer(),
                    authProperties.getJwt().getAudience(), account.getId().toString(),
                    valid.sessionId().toString(), "CANDIDATE", Instant.now().minusSeconds(i * 30L));
            assertRejected401("Bearer " + token);
            testedVectors++;
        }
        // 21..30: Wrong issuer or wrong audience
        for (int i = 0; i < 5; i++) {
            String wrongIss = signJwt(realSecret, "wrong-issuer-" + i,
                    authProperties.getJwt().getAudience(), account.getId().toString(),
                    valid.sessionId().toString(), "CANDIDATE", Instant.now().plusSeconds(300));
            assertRejected401("Bearer " + wrongIss);
            testedVectors++;

            String wrongAud = signJwt(realSecret, authProperties.getJwt().getIssuer(),
                    "wrong-audience-" + i, account.getId().toString(),
                    valid.sessionId().toString(), "CANDIDATE", Instant.now().plusSeconds(300));
            assertRejected401("Bearer " + wrongAud);
            testedVectors++;
        }
        // 31..40: Non-existent / random sid (not an active session)
        for (int i = 0; i < 10; i++) {
            String unknownSid = signJwt(realSecret, authProperties.getJwt().getIssuer(),
                    authProperties.getJwt().getAudience(), account.getId().toString(),
                    UUID.randomUUID().toString(), "CANDIDATE", Instant.now().plusSeconds(300));
            assertRejected401("Bearer " + unknownSid);
            testedVectors++;
        }
        // 41..50: Malformed / tampered / alg=none / missing Bearer prefix
        List<String> malformedHeaders = List.of(
                "Basic dXNlcjpwYXNz",
                "Bearer ",
                "Bearer not.a.jwt",
                "Bearer eyJhbGciOiJub25lIn0.eyJzdWIiOiIxMjMifQ.",
                "Bearer " + valid.accessToken() + "tampered",
                "Bearer " + valid.accessToken().substring(0, valid.accessToken().length() - 5) + "AAAAA",
                valid.accessToken(),
                "Bearer " + signJwt(realSecret, authProperties.getJwt().getIssuer(),
                        authProperties.getJwt().getAudience(), "not-a-uuid",
                        valid.sessionId().toString(), "CANDIDATE", Instant.now().plusSeconds(300)),
                "Bearer " + signJwt(realSecret, authProperties.getJwt().getIssuer(),
                        authProperties.getJwt().getAudience(), account.getId().toString(),
                        "not-a-uuid", "CANDIDATE", Instant.now().plusSeconds(300)),
                "Bearer " + signJwt(realSecret, authProperties.getJwt().getIssuer(),
                        authProperties.getJwt().getAudience(), account.getId().toString(),
                        valid.sessionId().toString(), "", Instant.now().plusSeconds(300))
        );
        for (String header : malformedHeaders) {
            assertRejected401(header);
            testedVectors++;
        }

        assertThat(testedVectors).isEqualTo(50);
    }

    private void assertRejected401(String authHeader) throws Exception {
        mockMvc.perform(get("/api/v1/sessions")
                        .header(HttpHeaders.AUTHORIZATION, authHeader))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").isNotEmpty())
                .andExpect(jsonPath("$.traceId").isNotEmpty());
    }

    private String signJwt(byte[] secret, String iss, String aud, String sub, String sid, String role, Instant exp)
            throws Exception {
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer(iss)
                .audience(aud)
                .subject(sub)
                .claim("sid", sid)
                .claim("role", role)
                .issueTime(Date.from(Instant.now().minusSeconds(5)))
                .expirationTime(Date.from(exp))
                .build();
        SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(secret));
        return jwt.serialize();
    }

    private void registerAccount(String email, String password, String locale) throws Exception {
        mockMvc.perform(post("/api/v1/accounts")
                        .header("Idempotency-Key", newKey("reg"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "%s",
                                  "locale": "%s",
                                  "termsVersion": "2026-01"
                                }
                                """.formatted(email, password, locale)))
                .andExpect(status().isAccepted());
    }

    private void verifyAccount(String email) throws Exception {
        String token = fetchLatestOutboxToken(email, "EMAIL_VERIFICATION");
        mockMvc.perform(post("/api/v1/verifications")
                        .header("Idempotency-Key", newKey("ver"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("ACTIVE"));
    }

    private String fetchLatestOutboxToken(String email, String type) {
        return outboxRepository
                .findFirstByRecipientEmailAndTemplateTypeOrderByCreatedAtDesc(Account.normalizeEmail(email), type)
                .orElseThrow()
                .getDevTokenPreview();
    }

    private SessionBundle loginUser(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/sessions")
                        .header("Idempotency-Key", newKey("login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "%s" }
                                """.formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return extractSessionBundle(result);
    }

    private SessionBundle extractSessionBundle(MvcResult result) throws Exception {
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        String refreshCookie = result.getResponse().getHeaders(HttpHeaders.SET_COOKIE).stream()
                .filter(h -> h.startsWith("IJCA_REFRESH="))
                .map(h -> h.substring("IJCA_REFRESH=".length()).split(";")[0])
                .findFirst()
                .orElseThrow();
        return new SessionBundle(
                json.get("accessToken").asText(),
                UUID.fromString(json.get("sessionId").asText()),
                json.get("csrfToken").asText(),
                refreshCookie
        );
    }

    private String newKey(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private record SessionBundle(String accessToken, UUID sessionId, String csrfToken, String refreshCookie) {
    }
}
