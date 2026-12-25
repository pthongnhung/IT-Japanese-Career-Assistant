package com.ijca.modules.career;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.api.ProfileSectionInput;
import com.ijca.modules.career.api.ProfileUpdateResult;
import com.ijca.modules.career.api.ProfileUseCase;
import com.ijca.modules.career.api.UpdateProfileRequest;
import com.ijca.modules.career.domain.CareerLevel;
import com.ijca.modules.career.domain.CareerTarget;
import com.ijca.modules.career.domain.JapaneseLevel;
import com.ijca.modules.career.domain.ProfileFact;
import com.ijca.modules.career.domain.ProfileProject;
import com.ijca.modules.career.domain.ProfileVersion;
import com.ijca.modules.career.infrastructure.CareerTargetRepository;
import com.ijca.modules.career.infrastructure.ProfileFactRepository;
import com.ijca.modules.career.infrastructure.ProfileProjectRepository;
import com.ijca.modules.career.infrastructure.ProfileVersionRepository;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.IdempotencyRecordRepository;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.CurrentAccountProvider;
import com.ijca.support.PostgresContainerSupport;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Kiểm thử tích hợp đầy đủ cho T006 (FR-PRO-002, UC-005, AUX-006, API-012,
 * BR-004, BR-007, BR-008, BR-030, BR-031, phần Backend của TC-023 & TC-024)
 * trên PostgreSQL 16 thật (Testcontainers + Flyway V1 & V2).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.api.profile.enabled=true",
        "springdoc.api-docs.enabled=true"
})
class ProfileApiIntegrationTest extends PostgresContainerSupport {

    @TestConfiguration
    static class StubAuthConfig {
        @Bean
        @Primary
        MutableProfileAccountProvider testProfileAccountProvider() {
            return new MutableProfileAccountProvider();
        }
    }

    static class MutableProfileAccountProvider implements CurrentAccountProvider {
        private final AtomicReference<UUID> currentAccountId = new AtomicReference<>();

        void authenticateAs(UUID accountId) {
            currentAccountId.set(accountId);
        }

        void clear() {
            currentAccountId.set(null);
        }

        @Override
        public Optional<UUID> getCurrentAccountId() {
            return Optional.ofNullable(currentAccountId.get());
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MutableProfileAccountProvider accountProvider;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CareerTargetRepository careerTargetRepository;

    @Autowired
    private ProfileVersionRepository profileVersionRepository;

    @Autowired
    private ProfileProjectRepository profileProjectRepository;

    @Autowired
    private ProfileFactRepository profileFactRepository;

    @Autowired
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ProfileUseCase profileUseCase;

    @MockitoSpyBean
    private IdempotencyPort idempotencyPort;

    private UUID accountAId;
    private UUID accountBId;
    private UUID pendingAccountId;

    @BeforeEach
    void setUp() {
        reset(idempotencyPort);
        accountProvider.clear();
        // Khóa an toàn bắt buộc: chỉ cho phép TRUNCATE trên đúng container Testcontainers riêng của bộ test
        assertConnectedToIsolatedTestContainer(dataSource, jdbcTemplate);
        jdbcTemplate.execute(
                "TRUNCATE TABLE idempotency_record, profile_fact, profile_project, profile_version, career_target, preference, account CASCADE"
        );

        Instant now = Instant.now();
        accountAId = UUID.randomUUID();
        accountBId = UUID.randomUUID();
        pendingAccountId = UUID.randomUUID();

        accountRepository.saveAllAndFlush(List.of(
                new Account(accountAId, "t006-user-a@example.com", "$2a$10$demoHashAccountA", AccountStatus.ACTIVE, now, now),
                new Account(accountBId, "t006-user-b@example.com", "$2a$10$demoHashAccountB", AccountStatus.ACTIVE, now, now),
                new Account(pendingAccountId, "t006-pending@example.com", "$2a$10$demoHashPending", AccountStatus.PENDING, null, now)
        ));
    }

    @AfterEach
    void tearDown() {
        reset(idempotencyPort);
        accountProvider.clear();
    }

    @Test
    void shouldReturnEmptyInitialProfileWithActiveTargetWhenNoVersionExistsYet() throws Exception {
        CareerTarget target = careerTargetRepository.saveAndFlush(new CareerTarget(
                UUID.randomUUID(),
                accountAId,
                "BACKEND",
                CareerLevel.INTERN,
                JapaneseLevel.N4,
                "Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.",
                1,
                true,
                Instant.now()
        ));

        accountProvider.authenticateAs(accountAId);
        mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.ETAG))
                .andExpect(jsonPath("$.profileVersionId").isEmpty())
                .andExpect(jsonPath("$.revision").value(0))
                .andExpect(jsonPath("$.target.targetId").value(target.getId().toString()))
                .andExpect(jsonPath("$.target.roleCode").value("BACKEND"))
                .andExpect(jsonPath("$.projects").isEmpty())
                .andExpect(jsonPath("$.workExperiences").isEmpty())
                .andExpect(jsonPath("$.certifications").isEmpty())
                .andExpect(jsonPath("$.achievedCertifications").isEmpty())
                .andExpect(jsonPath("$.achievedFacts").isEmpty());
    }

    @Test
    void tc023_shouldSaveTeamProjectWithBackendRoleCreateImmutableVersionAndNeverGenerateWorkExperienceOrAutoSkills() throws Exception {
        accountProvider.authenticateAs(accountAId);
        UUID draftProjectId = UUID.randomUUID();

        String projectJson = objectMapper.writeValueAsString(Map.of(
                "name", "Hệ thống đặt lịch phỏng vấn IT",
                "projectCategory", "TEAM",
                "teamSize", 4,
                "roleName", "Backend Developer",
                "contribution", "Thiết kế REST API Spring Boot và lược đồ PostgreSQL cho quản lý lịch phỏng vấn.",
                "result", "Hoàn thiện 12 endpoint và bộ kiểm thử tích hợp.",
                "evidenceUrl", "https://github.com/demo-candidate/ijca-booking",
                "startDate", "2025-09-01",
                "endDate", "2025-12-15",
                "technologies", List.of("Java", "Spring Boot", "PostgreSQL")
        ));

        String payload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(Map.of(
                        "id", draftProjectId.toString(),
                        "field", "PROJECT",
                        "value", projectJson,
                        "locator", "manual",
                        "confirmed", true
                )),
                "confirmedIds", List.of(draftProjectId.toString())
        ));

        MvcResult putRes = mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-tc023-create-v1")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.profileVersionId").isNotEmpty())
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.parentId").isEmpty())
                .andExpect(jsonPath("$.projectCount").value(1))
                .andExpect(jsonPath("$.workExperienceCount").value(0))
                .andExpect(jsonPath("$.itemsNeedingConfirmation").isEmpty())
                .andReturn();

        UUID version1Id = UUID.fromString(objectMapper.readTree(putRes.getResponse().getContentAsString())
                .get("profileVersionId").asText());

        // Mở lại hồ sơ sau khi lưu (kết quả bàn giao T006 & TC-023)
        mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.profileVersionId").value(version1Id.toString()))
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.projects.length()").value(1))
                .andExpect(jsonPath("$.projects[0].name").value("Hệ thống đặt lịch phỏng vấn IT"))
                .andExpect(jsonPath("$.projects[0].projectCategory").value("TEAM"))
                .andExpect(jsonPath("$.projects[0].teamSize").value(4))
                .andExpect(jsonPath("$.projects[0].roleName").value("Backend Developer"))
                .andExpect(jsonPath("$.projects[0].evidenceUrl").value("https://github.com/demo-candidate/ijca-booking"))
                .andExpect(jsonPath("$.projects[0].confirmed").value(true))
                .andExpect(jsonPath("$.workExperiences").isEmpty())
                .andExpect(jsonPath("$.versions.length()").value(1));

        // Kiểm chứng trực tiếp trên PostgreSQL: không sinh bản ghi WORK_EXPERIENCE hoặc SKILL tự động (BR-031)
        List<ProfileFact> factsInDb = profileFactRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(accountAId, version1Id);
        assertThat(factsInDb).isEmpty();
        List<ProfileProject> projectsInDb = profileProjectRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(accountAId, version1Id);
        assertThat(projectsInDb).hasSize(1);
        assertThat(projectsInDb.get(0).isConfirmed()).isTrue();
    }

    @Test
    void tc024_shouldExcludeAwaitingResultAndPlannedCertificationsFromAchievedFactsEvenWhenConfirmed() throws Exception {
        accountProvider.authenticateAs(accountAId);

        UUID jlptN3AwaitingId = UUID.randomUUID();
        UUID fePlannedId = UUID.randomUUID();
        UUID toeicAchievedConfirmedId = UUID.randomUUID();
        UUID jlptN4AchievedUnconfirmedId = UUID.randomUUID();

        List<Map<String, Object>> sections = List.of(
                Map.of(
                        "id", jlptN3AwaitingId.toString(),
                        "field", "CERTIFICATION",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "JLPT",
                                "level", "N3",
                                "status", "AWAITING_RESULT",
                                "issuer", "Japan Foundation / JEES",
                                "date", "2026-07-05"
                        )),
                        "locator", "manual",
                        "confirmed", true
                ),
                Map.of(
                        "id", fePlannedId.toString(),
                        "field", "CERTIFICATION",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "FE (Fundamental Information Technology Engineer)",
                                "status", "PLANNED",
                                "date", "2026-10"
                        )),
                        "locator", "manual",
                        "confirmed", true
                ),
                Map.of(
                        "id", toeicAchievedConfirmedId.toString(),
                        "field", "CERTIFICATION",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "TOEIC",
                                "level", "780",
                                "status", "ACHIEVED",
                                "issuer", "ETS",
                                "date", "2025-11-20",
                                "evidenceUrl", "https://certs.example.com/toeic-780"
                        )),
                        "locator", "manual",
                        "confirmed", true
                ),
                Map.of(
                        "id", jlptN4AchievedUnconfirmedId.toString(),
                        "field", "CERTIFICATION",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "JLPT",
                                "level", "N4",
                                "status", "ACHIEVED",
                                "date", "2025-07-06"
                        )),
                        "locator", "manual",
                        "confirmed", false
                )
        );

        String payload = objectMapper.writeValueAsString(Map.of(
                "sections", sections,
                "confirmedIds", List.of(
                        jlptN3AwaitingId.toString(),
                        fePlannedId.toString(),
                        toeicAchievedConfirmedId.toString()
                )
        ));

        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-tc024-certs-v1")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.achievedCertificationCount").value(1))
                .andExpect(jsonPath("$.itemsNeedingConfirmation.length()").value(1))
                .andExpect(jsonPath("$.itemsNeedingConfirmation[0].label").value("JLPT N4"));

        // TC-024: Khi xem dữ kiện đã đạt -> KHÔNG có chứng chỉ JLPT N3 (AWAITING_RESULT), KHÔNG có FE (PLANNED), KHÔNG có N4 chưa xác nhận
        mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.certifications.length()").value(4))
                .andExpect(jsonPath("$.achievedCertifications.length()").value(1))
                .andExpect(jsonPath("$.achievedCertifications[0].name").value("TOEIC"))
                .andExpect(jsonPath("$.achievedCertifications[0].status").value("ACHIEVED"))
                .andExpect(jsonPath("$.achievedFacts.length()").value(1))
                .andExpect(jsonPath("$.achievedFacts[0].field").value("CERTIFICATION"));
    }

    @Test
    void shouldCreateImmutableAppendOnlyVersionHistoryAndSupportJapaneseOnlyProjectNames() throws Exception {
        accountProvider.authenticateAs(accountAId);

        String v1Payload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(Map.of(
                        "field", "PROJECT",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "予約管理システム",
                                "projectCategory", "ACADEMIC",
                                "teamSize", 1,
                                "roleName", "バックエンド担当",
                                "contribution", "Spring BootとPostgreSQLで予約APIとテストを実装しました。",
                                "evidenceUrl", "https://github.com/demo-jp/yoyaku-api"
                        )),
                        "confirmed", false
                )),
                "confirmedIds", List.of()
        ));

        MvcResult v1Res = mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-jp-create-v1")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(v1Payload))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.itemsNeedingConfirmation.length()").value(1))
                .andReturn();

        UUID v1Id = UUID.fromString(objectMapper.readTree(v1Res.getResponse().getContentAsString())
                .get("profileVersionId").asText());

        // Cập nhật sang v2 bằng If-Match: "v1" và xác nhận dự án
        String v2Payload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(Map.of(
                        "field", "PROJECT",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "予約管理システム",
                                "projectCategory", "ACADEMIC",
                                "teamSize", 1,
                                "roleName", "バックエンド担当",
                                "contribution", "Spring BootとPostgreSQLで予約APIとテストを実装し、OpenAPI仕様を整備しました。",
                                "evidenceUrl", "https://github.com/demo-jp/yoyaku-api"
                        )),
                        "confirmed", true
                )),
                "confirmedIds", List.of()
        ));

        MvcResult v2Res = mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-jp-update-v2")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(v2Payload))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v2\""))
                .andExpect(jsonPath("$.revision").value(2))
                .andExpect(jsonPath("$.parentId").value(v1Id.toString()))
                .andReturn();

        UUID v2Id = UUID.fromString(objectMapper.readTree(v2Res.getResponse().getContentAsString())
                .get("profileVersionId").asText());

        // Xác minh bản v1 vẫn nguyên vẹn bất biến trong DB
        ProfileVersion storedV1 = profileVersionRepository.findByIdAndUserId(v1Id, accountAId).orElseThrow();
        ProfileVersion storedV2 = profileVersionRepository.findByIdAndUserId(v2Id, accountAId).orElseThrow();
        assertThat(storedV1.isCurrent()).isFalse();
        assertThat(storedV2.isCurrent()).isTrue();
        assertThat(storedV2.getParentId()).isEqualTo(v1Id);

        List<ProfileProject> v1Projects = profileProjectRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(accountAId, v1Id);
        List<ProfileProject> v2Projects = profileProjectRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(accountAId, v2Id);
        assertThat(v1Projects).hasSize(1);
        assertThat(v1Projects.get(0).isConfirmed()).isFalse();
        assertThat(v1Projects.get(0).getName()).isEqualTo("予約管理システム");
        assertThat(v1Projects.get(0).getProjectKey()).startsWith("prj-");
        assertThat(v2Projects).hasSize(1);
        assertThat(v2Projects.get(0).isConfirmed()).isTrue();
    }

    @Test
    void shouldRejectInvalidUrlsDateRangesCategoriesCertStatusesAndReportContradictions() throws Exception {
        accountProvider.authenticateAs(accountAId);

        // 1. Non-HTTPS URL + endDate < startDate -> 422
        String badProjectPayload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(Map.of(
                        "field", "PROJECT",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "Bad Project",
                                "projectCategory", "PERSONAL",
                                "teamSize", 1,
                                "contribution", "Testing validation",
                                "evidenceUrl", "http://insecure.example.com/repo",
                                "startDate", "2025-12-01",
                                "endDate", "2025-11-01"
                        ))
                )),
                "confirmedIds", List.of()
        ));

        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-invalid-url-date-01")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badProjectPayload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields").isArray());

        // 2. Invalid certification status -> 422
        String badCertPayload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(Map.of(
                        "field", "CERTIFICATION",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "JLPT",
                                "level", "N3",
                                "status", "PASSED_MAYBE"
                        ))
                )),
                "confirmedIds", List.of()
        ));

        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-invalid-cert-02")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(badCertPayload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        // 3. Contradiction detection: PERSONAL project with teamSize=3 and no roleName + duplicate cert statuses
        String contradictionPayload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(
                        Map.of(
                                "field", "PROJECT",
                                "value", objectMapper.writeValueAsString(Map.of(
                                        "name", "Personal Yet Team",
                                        "projectCategory", "PERSONAL",
                                        "teamSize", 3,
                                        "contribution", "Built backend module"
                                )),
                                "confirmed", false
                        ),
                        Map.of(
                                "field", "CERTIFICATION",
                                "value", objectMapper.writeValueAsString(Map.of(
                                        "name", "JLPT",
                                        "level", "N3",
                                        "status", "ACHIEVED"
                                )),
                                "confirmed", false
                        ),
                        Map.of(
                                "field", "CERTIFICATION",
                                "value", objectMapper.writeValueAsString(Map.of(
                                        "name", "JLPT",
                                        "level", "N3",
                                        "status", "AWAITING_RESULT"
                                )),
                                "confirmed", false
                        )
                ),
                "confirmedIds", List.of()
        ));

        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-contradictions-03")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(contradictionPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contradictions.length()").value(3));
    }

    @Test
    void br004_shouldReturn404WithoutLeakingOtherOwnerOrMutatingAnyDataForCrossOwnerAndNonExistentIds() throws Exception {
        // Tài khoản U2 (accountBId) tạo 1 dự án và 1 chứng chỉ đã lưu
        accountProvider.authenticateAs(accountBId);
        String payloadU2 = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(
                        Map.of(
                                "field", "PROJECT",
                                "value", objectMapper.writeValueAsString(Map.of(
                                        "name", "Project Owned By U2",
                                        "projectCategory", "PERSONAL",
                                        "teamSize", 1,
                                        "contribution", "Implemented private backend module."
                                )),
                                "confirmed", false
                        ),
                        Map.of(
                                "field", "CERTIFICATION",
                                "value", objectMapper.writeValueAsString(Map.of(
                                        "name", "JLPT",
                                        "level", "N2",
                                        "status", "ACHIEVED"
                                )),
                                "confirmed", false
                        )
                ),
                "confirmedIds", List.of()
        ));

        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-u2-seed-profile-01")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadU2))
                .andExpect(status().isOk());

        MvcResult getU2Before = mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode u2Json = objectMapper.readTree(getU2Before.getResponse().getContentAsString());
        String u2ProjectId = u2Json.get("projects").get(0).get("id").asText();
        String u2FactId = u2Json.get("certifications").get(0).get("id").asText();
        String u2VersionIdBefore = u2Json.get("profileVersionId").asText();

        // Chuyển sang tài khoản U1 (accountAId) đã xác thực & đủ quyền
        accountProvider.authenticateAs(accountAId);
        mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(0))
                .andExpect(jsonPath("$.projects").isEmpty());

        // 1. U1 tham chiếu ID dự án thuộc U2 trong confirmedIds -> BR-004 trả 404, không lộ U2
        String crossOwnerConfirmedOnly = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(),
                "confirmedIds", List.of(u2ProjectId)
        ));
        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-u1-cross-confirmed-01")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crossOwnerConfirmedOnly))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.messageKey").value("profile.resource.not_found"));

        // 2. U1 tham chiếu ID dữ kiện (fact) thuộc U2 trong confirmedIds -> 404 giống hệt
        String crossOwnerFactConfirmed = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(),
                "confirmedIds", List.of(u2FactId)
        ));
        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-u1-cross-fact-02")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crossOwnerFactConfirmed))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.messageKey").value("profile.resource.not_found"));

        // 3. U1 gán ID dự án thuộc U2 vào cả sections[].id và confirmedIds -> 404 giống hệt
        String crossOwnerInSection = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(Map.of(
                        "id", u2ProjectId,
                        "field", "PROJECT",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "Hijack attempt",
                                "projectCategory", "PERSONAL",
                                "teamSize", 1,
                                "contribution", "Must be rejected with 404 by BR-004"
                        )),
                        "confirmed", true
                )),
                "confirmedIds", List.of(u2ProjectId)
        ));
        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-u1-cross-section-03")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(crossOwnerInSection))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.messageKey").value("profile.resource.not_found"));

        // 4. Đối chiếu ID không tồn tại trong confirmedIds -> trả CÙNG 404 RESOURCE_NOT_FOUND (không tạo kênh phân biệt tồn tại U2)
        String nonExistentId = UUID.randomUUID().toString();
        String nonExistentPayload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(),
                "confirmedIds", List.of(nonExistentId)
        ));
        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-u1-nonexistent-04")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(nonExistentPayload))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.messageKey").value("profile.resource.not_found"));

        // 5. Xác minh trực tiếp DB: U1 không phát sinh phiên bản nào; U2 giữ nguyên phiên bản và trạng thái confirmed = false
        assertThat(profileVersionRepository.findAllByUserIdOrderByRevDesc(accountAId)).isEmpty();
        List<ProfileVersion> u2VersionsAfter = profileVersionRepository.findAllByUserIdOrderByRevDesc(accountBId);
        assertThat(u2VersionsAfter).hasSize(1);
        assertThat(u2VersionsAfter.get(0).getId().toString()).isEqualTo(u2VersionIdBefore);

        List<ProfileProject> u2ProjectsAfter = profileProjectRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(accountBId, u2VersionsAfter.get(0).getId());
        assertThat(u2ProjectsAfter).hasSize(1);
        assertThat(u2ProjectsAfter.get(0).isConfirmed()).isFalse();

        List<ProfileFact> u2FactsAfter = profileFactRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(accountBId, u2VersionsAfter.get(0).getId());
        assertThat(u2FactsAfter).hasSize(1);
        assertThat(u2FactsAfter.get(0).isConfirmed()).isFalse();
    }

    @Test
    void br004_shouldPreserve401Unauthenticated403PendingRejectOwnerIdPayloadAndAllowNewClientIds() throws Exception {
        // 1. Chưa xác thực -> 401 UNAUTHORIZED (khi API bật trong test)
        mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-unauth-key-0001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sections\":[],\"confirmedIds\":[]}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // 2. Tài khoản chưa xác minh (PENDING) -> 403 ACCOUNT_FORBIDDEN (KHÔNG đổi thành 404)
        accountProvider.authenticateAs(pendingAccountId);
        mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_FORBIDDEN"));

        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-pending-key-0002")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sections\":[],\"confirmedIds\":[]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_FORBIDDEN"));

        // 3. Payload tự gán ownerId ở root hoặc trong sections[] trái schema (BR-004 & additionalProperties: false) -> 422
        accountProvider.authenticateAs(accountAId);
        String rootOwnerIdPayload = objectMapper.writeValueAsString(Map.of(
                "ownerId", accountBId.toString(),
                "sections", List.of(),
                "confirmedIds", List.of()
        ));
        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-ownerid-root-0003")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rootOwnerIdPayload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields[0]").value("ownerId"));

        String sectionOwnerIdPayload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(Map.of(
                        "ownerId", accountBId.toString(),
                        "field", "PROJECT",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "Bad Schema",
                                "projectCategory", "PERSONAL",
                                "teamSize", 1,
                                "contribution", "Should fail additionalProperties"
                        ))
                )),
                "confirmedIds", List.of()
        ));
        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-ownerid-sec-0004")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(sectionOwnerIdPayload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields[0]").value("sections[0].ownerId"));

        assertThat(profileVersionRepository.findAllByUserIdOrderByRevDesc(accountAId)).isEmpty();

        // 4. ID mới do client tự tạo để tạo + xác nhận đồng thời trong cùng payload -> 200 OK (hợp lệ theo nghiệp vụ)
        UUID freshClientUuid = UUID.randomUUID();
        String validFreshIdPayload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(Map.of(
                        "id", freshClientUuid.toString(),
                        "field", "PROJECT",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "Fresh Client UUID Project",
                                "projectCategory", "PERSONAL",
                                "teamSize", 1,
                                "contribution", "Verified fresh client-side ID creation."
                        )),
                        "confirmed", true
                )),
                "confirmedIds", List.of(freshClientUuid.toString())
        ));
        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-fresh-uuid-0005")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validFreshIdPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.projectCount").value(1));
    }

    @Test
    void shouldSaveSoloPersonalJapaneseOnlyProjectAndReadBackExactContentViaGet() throws Exception {
        accountProvider.authenticateAs(accountAId);
        UUID soloId = UUID.randomUUID();

        String soloPayload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(Map.of(
                        "id", soloId.toString(),
                        "field", "PROJECT",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "個人ポートフォリオ管理ツール",
                                "projectCategory", "PERSONAL",
                                "teamSize", 1,
                                "roleName", "個人開発者",
                                "contribution", "ReactとSpring Bootを用いて設計からテストまで一人で実装しました。",
                                "result", "ローカル環境でのE2E自動テストを整備しました。",
                                "evidenceUrl", "https://github.com/demo-jp/personal-portfolio-tool",
                                "startDate", "2025-10",
                                "endDate", "2025-12"
                        )),
                        "locator", "manual",
                        "confirmed", true
                )),
                "confirmedIds", List.of(soloId.toString())
        ));

        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-solo-jp-create-01")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(soloPayload))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.revision").value(1))
                .andExpect(jsonPath("$.projectCount").value(1))
                .andExpect(jsonPath("$.workExperienceCount").value(0))
                .andExpect(jsonPath("$.contradictions").isEmpty());

        mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.projects.length()").value(1))
                .andExpect(jsonPath("$.projects[0].name").value("個人ポートフォリオ管理ツール"))
                .andExpect(jsonPath("$.projects[0].projectCategory").value("PERSONAL"))
                .andExpect(jsonPath("$.projects[0].teamSize").value(1))
                .andExpect(jsonPath("$.projects[0].roleName").value("個人開発者"))
                .andExpect(jsonPath("$.projects[0].contribution").value("ReactとSpring Bootを用いて設計からテストまで一人で実装しました。"))
                .andExpect(jsonPath("$.projects[0].result").value("ローカル環境でのE2E自動テストを整備しました。"))
                .andExpect(jsonPath("$.projects[0].evidenceUrl").value("https://github.com/demo-jp/personal-portfolio-tool"))
                .andExpect(jsonPath("$.projects[0].startDate").value("2025-10"))
                .andExpect(jsonPath("$.projects[0].endDate").value("2025-12"))
                .andExpect(jsonPath("$.projects[0].confirmed").value(true))
                .andExpect(jsonPath("$.workExperiences").isEmpty());
    }

    @Test
    void shouldEnforceIdempotencyReplayConflict409Precondition412ConcurrencyAndAtomicRollback() throws Exception {
        accountProvider.authenticateAs(accountAId);

        String v1Payload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(Map.of(
                        "field", "PROJECT",
                        "value", objectMapper.writeValueAsString(Map.of(
                                "name", "Core Portfolio App",
                                "projectCategory", "PERSONAL",
                                "teamSize", 1,
                                "contribution", "Built React UI and Java API."
                        )),
                        "confirmed", true
                )),
                "confirmedIds", List.of()
        ));

        // 1. Missing precondition -> 412
        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-idem-key-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(v1Payload))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("PRECONDITION_REQUIRED"));

        // 2. Create v1
        MvcResult firstRes = mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-idem-key-0001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(v1Payload))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andReturn();
        String v1Id = objectMapper.readTree(firstRes.getResponse().getContentAsString())
                .get("profileVersionId").asText();

        // 3. Replay same Idempotency-Key + same payload -> 200 same profileVersionId & ETag
        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-idem-key-0001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(v1Payload))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.profileVersionId").value(v1Id))
                .andExpect(jsonPath("$.revision").value(1));

        // 4. Same Idempotency-Key + different payload -> 409 IDEMPOTENCY_CONFLICT
        String differentPayload = objectMapper.writeValueAsString(Map.of(
                "sections", List.of(),
                "confirmedIds", List.of()
        ));
        mockMvc.perform(put("/api/v1/me/profile")
                        .header("Idempotency-Key", "t006-idem-key-0001")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(differentPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

        // 5. Atomic rollback when idempotency store fails during v1 -> v2
        doThrow(new DataRetrievalFailureException("Simulated DB failure"))
                .when(idempotencyPort).storeRecord(any());

        UpdateProfileRequest rollbackReq = new UpdateProfileRequest(
                List.of(new ProfileSectionInput(
                        null,
                        "PROJECT",
                        objectMapper.writeValueAsString(Map.of(
                                "name", "Should Rollback",
                                "projectCategory", "PERSONAL",
                                "teamSize", 1,
                                "contribution", "Must not persist"
                        )),
                        "manual",
                        true
                )),
                List.of()
        );
        assertThatThrownBy(() -> profileUseCase.upsertProfile(
                accountAId, rollbackReq, "t006-rollback-key-01", "\"v1\"", null
        )).isInstanceOf(DataRetrievalFailureException.class);
        reset(idempotencyPort);

        List<ProfileVersion> afterRollback = profileVersionRepository.findAllByUserIdOrderByRevDesc(accountAId);
        assertThat(afterRollback).hasSize(1);
        assertThat(afterRollback.get(0).isCurrent()).isTrue();
        assertThat(afterRollback.get(0).getRev()).isEqualTo(1);

        // 6. Concurrent updates with If-Match: "v1" -> exactly 1 succeeds (v2) and 1 gets 412
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Callable<Integer> task1 = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    ProfileUpdateResult res = profileUseCase.upsertProfile(
                            accountAId,
                            new UpdateProfileRequest(List.of(), List.of()),
                            "t006-concurrent-key-01",
                            "\"v1\"",
                            null
                    );
                    return res.body().revision();
                } catch (ApiException ex) {
                    return -ex.getStatus().value();
                }
            };
            Callable<Integer> task2 = () -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    ProfileUpdateResult res = profileUseCase.upsertProfile(
                            accountAId,
                            new UpdateProfileRequest(List.of(), List.of()),
                            "t006-concurrent-key-02",
                            "\"v1\"",
                            null
                    );
                    return res.body().revision();
                } catch (ApiException ex) {
                    return -ex.getStatus().value();
                }
            };

            Future<Integer> f1 = executor.submit(task1);
            Future<Integer> f2 = executor.submit(task2);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Integer> outcomes = new ArrayList<>();
            outcomes.add(f1.get(15, TimeUnit.SECONDS));
            outcomes.add(f2.get(15, TimeUnit.SECONDS));

            assertThat(outcomes).containsExactlyInAnyOrder(2, -412);
        } finally {
            executor.shutdownNow();
        }

        List<ProfileVersion> finalVersions = profileVersionRepository.findAllByUserIdOrderByRevDesc(accountAId);
        assertThat(finalVersions).hasSize(2);
        assertThat(finalVersions.stream().filter(ProfileVersion::isCurrent).count()).isEqualTo(1);
    }

    @Test
    void shouldExposeAux006AndApi012InBusinessOpenApiGroupWhenEnabled() throws Exception {
        mockMvc.perform(get("/v3/api-docs/02-business-api-v1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/me/profile'].get.operationId").value("aux_006"))
                .andExpect(jsonPath("$.paths['/api/v1/me/profile'].put.operationId").value("api_012"));
    }
}
