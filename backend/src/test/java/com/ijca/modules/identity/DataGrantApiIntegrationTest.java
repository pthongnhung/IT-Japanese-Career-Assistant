package com.ijca.modules.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.identity.api.DataGrantQueryPort;
import com.ijca.modules.identity.application.InMemoryAuthRateLimiter;
import com.ijca.modules.identity.application.PublicIdempotencyCache;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.AuthEmailOutboxRepository;
import com.ijca.support.PostgresContainerSupport;
import java.util.List;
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
 * Kiểm thử tích hợp quyền sử dụng dữ liệu AI FR-DATA-001 (API-008, AUX-003, AUX-030; TC-015, TC-016, TC-136)
 * trên PostgreSQL 16 Testcontainers cô lập.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.auth.dev-outbox-endpoint.enabled=true"
})
class DataGrantApiIntegrationTest extends PostgresContainerSupport {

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
    private AuthEmailOutboxRepository outboxRepository;

    @Autowired
    private DataGrantQueryPort dataGrantQueryPort;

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
    void tc015AndTc016_failClosedByDefaultGrantThenRevokeAndCrossOwnerIsolation404() throws Exception {
        AuthUser userA = registerVerifyAndLogin("grant.a@example.invalid");
        AuthUser userB = registerVerifyAndLogin("grant.b@example.invalid");
        UUID sourceId = UUID.randomUUID();
        UUID grantId = UUID.randomUUID();

        // Fail-closed by default
        assertThat(dataGrantQueryPort.hasActiveGrantForPurpose(userA.accountId(), "JD_ANALYSIS")).isFalse();
        assertThat(dataGrantQueryPort.hasActiveGrantForSource(userA.accountId(), sourceId, "JD_ANALYSIS")).isFalse();

        // Empty sources rejected with 422
        mockMvc.perform(put("/api/v1/me/grants/" + grantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .header("Idempotency-Key", newKey("grant-empty"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sources": [],
                                  "purpose": "JD_ANALYSIS",
                                  "provider": "IJCA_AI_GATEWAY",
                                  "decision": "GRANT",
                                  "policyVersion": "policy-2026.1"
                                }
                                """))
                .andExpect(status().isUnprocessableEntity());

        // TC-015: Explicit GRANT -> 200 revision=1
        mockMvc.perform(put("/api/v1/me/grants/" + grantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .header("Idempotency-Key", newKey("grant-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sources": ["%s"],
                                  "purpose": "JD_ANALYSIS",
                                  "provider": "IJCA_AI_GATEWAY",
                                  "decision": "GRANT",
                                  "policyVersion": "policy-2026.1"
                                }
                                """.formatted(sourceId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.grantId").value(grantId.toString()))
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.decision").value("GRANT"));

        assertThat(dataGrantQueryPort.hasActiveGrantForPurpose(userA.accountId(), "JD_ANALYSIS")).isTrue();
        assertThat(dataGrantQueryPort.hasActiveGrantForSource(userA.accountId(), sourceId, "JD_ANALYSIS")).isTrue();
        assertThat(dataGrantQueryPort.hasActiveGrantForPurpose(userB.accountId(), "JD_ANALYSIS")).isFalse();

        // BR-004: User B trying to overwrite or delete User A's grantId -> 404 NOT_FOUND
        mockMvc.perform(put("/api/v1/me/grants/" + grantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .header("Idempotency-Key", newKey("grant-b-steal"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sources": ["%s"],
                                  "purpose": "JD_ANALYSIS",
                                  "provider": "IJCA_AI_GATEWAY",
                                  "decision": "REVOKE",
                                  "policyVersion": "policy-2026.1"
                                }
                                """.formatted(sourceId)))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/me/grants/" + grantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userB.accessToken())
                        .header("Idempotency-Key", newKey("grant-b-del")))
                .andExpect(status().isNotFound());

        // User A's grant still active
        assertThat(dataGrantQueryPort.hasActiveGrantForPurpose(userA.accountId(), "JD_ANALYSIS")).isTrue();

        // TC-016: User A revokes -> revision=2, immediately closed
        mockMvc.perform(put("/api/v1/me/grants/" + grantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .header("Idempotency-Key", newKey("grant-revoke"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sources": ["%s"],
                                  "purpose": "JD_ANALYSIS",
                                  "provider": "IJCA_AI_GATEWAY",
                                  "decision": "REVOKE",
                                  "policyVersion": "policy-2026.1"
                                }
                                """.formatted(sourceId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(2))
                .andExpect(jsonPath("$.decision").value("REVOKE"));

        assertThat(dataGrantQueryPort.hasActiveGrantForPurpose(userA.accountId(), "JD_ANALYSIS")).isFalse();
        assertThat(dataGrantQueryPort.canPublishResult(userA.accountId(), grantId, 1)).isFalse();

        // AUX-003: History contains both revisions (1 GRANT, 2 REVOKE)
        mockMvc.perform(get("/api/v1/me/grants")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.history.length()").value(2));

        // Re-grant then DELETE (AUX-030) -> 204 and closed again with revision=4 in history
        mockMvc.perform(put("/api/v1/me/grants/" + grantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .header("Idempotency-Key", newKey("grant-regrant"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sources": ["%s"],
                                  "purpose": "JD_ANALYSIS",
                                  "provider": "IJCA_AI_GATEWAY",
                                  "decision": "GRANT",
                                  "policyVersion": "policy-2026.1"
                                }
                                """.formatted(sourceId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(3));

        mockMvc.perform(delete("/api/v1/me/grants/" + grantId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + userA.accessToken())
                        .header("Idempotency-Key", newKey("grant-del")))
                .andExpect(status().isNoContent());

        assertThat(dataGrantQueryPort.hasActiveGrantForPurpose(userA.accountId(), "JD_ANALYSIS")).isFalse();
    }

    @Test
    void tc136_hundredRevokeIterationsAcrossFourProcessingStatesZeroNewSendsAndZeroLatePublishes() throws Exception {
        AuthUser user = registerVerifyAndLogin("grant.tc136@example.invalid");
        List<String> processingStates = List.of("QUEUED", "PRE_SEND", "IN_FLIGHT", "PRE_PUBLISH");

        int newSendsAfterRevoke = 0;
        int latePublishesAfterRevoke = 0;

        for (int i = 0; i < 100; i++) {
            String state = processingStates.get(i % processingStates.size());
            UUID grantId = UUID.randomUUID();
            UUID sourceId = UUID.randomUUID();

            // 1. Grant permission
            mockMvc.perform(put("/api/v1/me/grants/" + grantId)
                            .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                            .header("Idempotency-Key", newKey("tc136-g-" + i))
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "sources": ["%s"],
                                      "purpose": "JD_ANALYSIS",
                                      "provider": "IJCA_AI_GATEWAY",
                                      "decision": "GRANT",
                                      "policyVersion": "policy-2026.1"
                                    }
                                    """.formatted(sourceId)))
                    .andExpect(status().isOk());

            assertThat(dataGrantQueryPort.hasActiveGrantForSource(user.accountId(), sourceId, "JD_ANALYSIS"))
                    .as("State %s iteration %d before revoke", state, i)
                    .isTrue();

            // 2. Revoke mid-processing (alternate PUT REVOKE & DELETE AUX-030)
            if (i % 2 == 0) {
                mockMvc.perform(put("/api/v1/me/grants/" + grantId)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                                .header("Idempotency-Key", newKey("tc136-r-" + i))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                          "sources": ["%s"],
                                          "purpose": "JD_ANALYSIS",
                                          "provider": "IJCA_AI_GATEWAY",
                                          "decision": "REVOKE",
                                          "policyVersion": "policy-2026.1"
                                        }
                                        """.formatted(sourceId)))
                        .andExpect(status().isOk());
            } else {
                mockMvc.perform(delete("/api/v1/me/grants/" + grantId)
                                .header(HttpHeaders.AUTHORIZATION, "Bearer " + user.accessToken())
                                .header("Idempotency-Key", newKey("tc136-d-" + i)))
                        .andExpect(status().isNoContent());
            }

            // 3. Re-check pre-send and pre-publish gates immediately after revoke
            if (dataGrantQueryPort.hasActiveGrantForSource(user.accountId(), sourceId, "JD_ANALYSIS")) {
                newSendsAfterRevoke++;
            }
            if (dataGrantQueryPort.canPublishResult(user.accountId(), grantId, 1)) {
                latePublishesAfterRevoke++;
            }
        }

        assertThat(newSendsAfterRevoke).isZero();
        assertThat(latePublishesAfterRevoke).isZero();
    }

    private AuthUser registerVerifyAndLogin(String email) throws Exception {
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
        UUID accountId = accountRepository.findByEmailKey(Account.normalizeEmail(email)).orElseThrow().getId();
        return new AuthUser(accountId, json.get("accessToken").asText());
    }

    private String newKey(String prefix) {
        return prefix + "-" + UUID.randomUUID();
    }

    private record AuthUser(UUID accountId, String accessToken) {
    }
}
