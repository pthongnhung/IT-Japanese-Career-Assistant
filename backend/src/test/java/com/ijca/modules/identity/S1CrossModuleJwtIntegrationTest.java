package com.ijca.modules.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.identity.application.InMemoryAuthRateLimiter;
import com.ijca.modules.identity.application.PublicIdempotencyCache;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.infrastructure.AuthEmailOutboxRepository;
import com.ijca.support.PostgresContainerSupport;
import java.util.UUID;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Kiểm thử tích hợp liên module (S1 -> T004..T010) với Spring Security + AccessJWT + FR-DATA-001 THẬT
 * (không dùng mock CurrentAccountProvider hay JdContentPermissionPort).
 * Chỉ bật 5 feature flag trong phạm vi bài test này để giữ an toàn cấu hình mặc định.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.auth.dev-outbox-endpoint.enabled=true",
        "app.api.preferences.enabled=true",
        "app.api.career-target.enabled=true",
        "app.api.profile.enabled=true",
        "app.api.job-descriptions.enabled=true",
        "app.api.cvs.enabled=true"
})
class S1CrossModuleJwtIntegrationTest extends PostgresContainerSupport {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private AuthEmailOutboxRepository outboxRepository;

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
    void realJwtEndToEndAcrossPreferencesTargetProfileJdWithConsentAndCvPlusRevocation() throws Exception {
        // 1. Unauthenticated requests fail closed with 401
        mockMvc.perform(get("/api/v1/me/preferences")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/me/profile")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/cvs")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/me/grants")).andExpect(status().isUnauthorized());

        // 2. Register, verify, login User A & User B with real JWT
        String tokenA = registerVerifyAndLogin("e2e.user.a@example.invalid");
        String tokenB = registerVerifyAndLogin("e2e.user.b@example.invalid");

        // 3. T004 Preferences with real JWT (create with If-None-Match: * then GET)
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .header("Idempotency-Key", newKey("pref"))
                        .header("If-None-Match", "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "uiLang": "vi",
                                  "taskLang": "ja",
                                  "feedbackLang": "vi",
                                  "zone": "Asia/Ho_Chi_Minh"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uiLang").value("vi"));

        mockMvc.perform(get("/api/v1/me/preferences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskLang").value("ja"));

        // 4. T005 Career Target with real JWT
        mockMvc.perform(put("/api/v1/me/target")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .header("Idempotency-Key", newKey("target"))
                        .header("If-None-Match", "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "BACKEND",
                                  "level": "JUNIOR",
                                  "japaneseLevel": "N3",
                                  "goal": "Chuẩn bị phỏng vấn Backend Java tại công ty Nhật Bản."
                                }
                                """))
                .andExpect(status().isOk());

        // 5. T006 Profile with real JWT
        mockMvc.perform(get("/api/v1/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk());

        // 6. T007 JD Extraction BEFORE FR-DATA-001 consent -> 403 fail-closed!
        String jdBody = """
                {
                  "text": "Yêu cầu bắt buộc: Kinh nghiệm phát triển Backend Java Spring Boot, PostgreSQL 16 và xây dựng REST API ổn định cho dự án Nhật Bản.",
                  "taskLang": "vi",
                  "feedbackLang": "vi"
                }
                """;
        mockMvc.perform(post("/api/v1/job-descriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .header("Idempotency-Key", newKey("jd-denied"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jdBody))
                .andExpect(status().isForbidden());

        // 7. Grant JD_ANALYSIS via API-008 -> JD Extraction succeeds (202)!
        UUID grantId = UUID.randomUUID();
        mockMvc.perform(put("/api/v1/me/grants/" + grantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .header("Idempotency-Key", newKey("grant-jd"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sources": ["%s"],
                                  "purpose": "JD_ANALYSIS",
                                  "provider": "IJCA_AI_GATEWAY",
                                  "decision": "GRANT",
                                  "policyVersion": "policy-2026.1"
                                }
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isOk());

        MvcResult jdCreated = mockMvc.perform(post("/api/v1/job-descriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .header("Idempotency-Key", newKey("jd-allowed"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jdBody))
                .andExpect(status().isAccepted())
                .andReturn();
        String jobId = objectMapper.readTree(jdCreated.getResponse().getContentAsString()).get("jobId").asText();

        // User B cannot read User A's job -> 404 (BR-004)
        mockMvc.perform(get("/api/v1/jobs/" + jobId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenB))
                .andExpect(status().isNotFound());

        // 8. Revoke JD_ANALYSIS via AUX-030 -> next JD Extraction immediately 403 again!
        mockMvc.perform(delete("/api/v1/me/grants/" + grantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .header("Idempotency-Key", newKey("grant-rev")))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/job-descriptions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .header("Idempotency-Key", newKey("jd-revoked"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(jdBody))
                .andExpect(status().isForbidden());

        // 9. T010 CV list with real JWT -> 200
        mockMvc.perform(get("/api/v1/cvs")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isOk());

        // 10. Logout all sessions -> previously valid JWT immediately returns 401
        mockMvc.perform(delete("/api/v1/sessions/all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA)
                        .header("Idempotency-Key", newKey("logout-all")))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/me/preferences")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenA))
                .andExpect(status().isUnauthorized());
    }

    private String registerVerifyAndLogin(String email) throws Exception {
        mockMvc.perform(post("/api/v1/accounts")
                        .header("Idempotency-Key", newKey("reg"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "%s",
                                  "password": "StrongPassword123!",
                                  "locale": "vi",
                                  "termsVersion": "2026-01"
                                }
                                """.formatted(email)))
                .andExpect(status().isAccepted());

        String token = outboxRepository
                .findFirstByRecipientEmailAndTemplateTypeOrderByCreatedAtDesc(
                        Account.normalizeEmail(email), "EMAIL_VERIFICATION")
                .orElseThrow()
                .getDevTokenPreview();

        mockMvc.perform(post("/api/v1/verifications")
                        .header("Idempotency-Key", newKey("ver"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "token": "%s" }
                                """.formatted(token)))
                .andExpect(status().isOk());

        MvcResult login = mockMvc.perform(post("/api/v1/sessions")
                        .header("Idempotency-Key", newKey("login"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "password": "StrongPassword123!" }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode json = objectMapper.readTree(login.getResponse().getContentAsString());
        return json.get("accessToken").asText();
    }

    private String newKey(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }
}
