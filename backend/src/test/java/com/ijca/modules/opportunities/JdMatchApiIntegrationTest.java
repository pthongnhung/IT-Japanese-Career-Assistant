package com.ijca.modules.opportunities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.domain.CareerLevel;
import com.ijca.modules.career.domain.CareerTarget;
import com.ijca.modules.career.domain.FactSourceType;
import com.ijca.modules.career.domain.JapaneseLevel;
import com.ijca.modules.career.domain.ProfileFact;
import com.ijca.modules.career.domain.ProfileProject;
import com.ijca.modules.career.domain.ProfileVersion;
import com.ijca.modules.career.domain.ProjectCategory;
import com.ijca.modules.career.infrastructure.CareerTargetRepository;
import com.ijca.modules.career.infrastructure.ProfileFactRepository;
import com.ijca.modules.career.infrastructure.ProfileProjectRepository;
import com.ijca.modules.career.infrastructure.ProfileVersionRepository;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.opportunities.api.CreateJdMatchResponse;
import com.ijca.modules.opportunities.api.JdContentPermissionPort;
import com.ijca.modules.opportunities.api.JobDescriptionUseCase;
import com.ijca.modules.opportunities.domain.JdRequirement;
import com.ijca.modules.opportunities.domain.JdRequirementCategory;
import com.ijca.modules.opportunities.domain.JdVersion;
import com.ijca.modules.opportunities.domain.MatchResult;
import com.ijca.modules.opportunities.infrastructure.JdRequirementRepository;
import com.ijca.modules.opportunities.infrastructure.JdVersionRepository;
import com.ijca.modules.opportunities.infrastructure.MatchResultItemRepository;
import com.ijca.modules.opportunities.infrastructure.MatchResultRepository;
import com.ijca.shared.api.CurrentAccountProvider;
import com.ijca.support.PostgresContainerSupport;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Kiểm thử tích hợp đầy đủ cho T009 (API-026 POST /api/v1/job-descriptions/{id}/matches)
 * trên PostgreSQL 16 thật (Testcontainers cô lập + Flyway V1–V5).
 * Dùng dữ liệu giả độc lập, không sửa seed T007 và không chạm ijca_db cục bộ.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.api.job-descriptions.enabled=true",
        "springdoc.api-docs.enabled=true"
})
class JdMatchApiIntegrationTest extends PostgresContainerSupport {

    @TestConfiguration
    static class StubPortsConfig {
        @Bean
        @Primary
        MutableMatchAccountProvider testMatchAccountProvider() {
            return new MutableMatchAccountProvider();
        }

        @Bean
        @Primary
        MutableMatchPermissionPort testMatchPermissionPort() {
            return new MutableMatchPermissionPort();
        }
    }

    static class MutableMatchAccountProvider implements CurrentAccountProvider {
        private final AtomicReference<UUID> currentAccountId = new AtomicReference<>();
        private final ThreadLocal<UUID> threadAccountId = new ThreadLocal<>();

        void authenticateAs(UUID accountId) {
            currentAccountId.set(accountId);
        }

        void authenticateThreadAs(UUID accountId) {
            threadAccountId.set(accountId);
        }

        void clearThread() {
            threadAccountId.remove();
        }

        void clear() {
            threadAccountId.remove();
            currentAccountId.set(null);
        }

        @Override
        public Optional<UUID> getCurrentAccountId() {
            UUID scoped = threadAccountId.get();
            if (scoped != null) {
                return Optional.of(scoped);
            }
            return Optional.ofNullable(currentAccountId.get());
        }
    }

    static class MutableMatchPermissionPort implements JdContentPermissionPort {
        private final Set<UUID> grantedOwners = ConcurrentHashMap.newKeySet();

        void grant(UUID ownerId) {
            grantedOwners.add(ownerId);
        }

        void revoke(UUID ownerId) {
            grantedOwners.remove(ownerId);
        }

        void revokeAll() {
            grantedOwners.clear();
        }

        @Override
        public boolean hasActiveJdContentPermission(UUID ownerId) {
            return ownerId != null && grantedOwners.contains(ownerId);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MutableMatchAccountProvider accountProvider;

    @Autowired
    private MutableMatchPermissionPort permissionPort;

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
    private JdVersionRepository jdVersionRepository;

    @Autowired
    private JdRequirementRepository jdRequirementRepository;

    @Autowired
    private MatchResultRepository matchResultRepository;

    @Autowired
    private MatchResultItemRepository matchResultItemRepository;

    @Autowired
    private JobDescriptionUseCase jobDescriptionUseCase;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID accountAId;
    private UUID accountBId;
    private UUID pendingAccountId;

    @BeforeEach
    void setUp() throws Exception {
        accountProvider.clear();
        permissionPort.revokeAll();

        // Khóa an toàn bắt buộc: chỉ cho phép TRUNCATE trên container Testcontainers riêng của bộ test
        assertConnectedToIsolatedTestContainer(dataSource, jdbcTemplate);
        jdbcTemplate.execute(
                "TRUNCATE TABLE idempotency_record, match_result_item, match_result, "
                        + "jd_requirement_decision, jd_extraction_job, jd_requirement, jd_version, "
                        + "profile_fact, profile_project, profile_version, career_target, preference, account CASCADE"
        );

        Instant now = Instant.now();
        accountAId = UUID.randomUUID();
        accountBId = UUID.randomUUID();
        pendingAccountId = UUID.randomUUID();

        accountRepository.saveAllAndFlush(List.of(
                new Account(accountAId, "t009-user-a@example.com", "$2a$10$demoHashT009A", AccountStatus.ACTIVE, now, now),
                new Account(accountBId, "t009-user-b@example.com", "$2a$10$demoHashT009B", AccountStatus.ACTIVE, now, now),
                new Account(pendingAccountId, "t009-pending@example.com", "$2a$10$demoHashT009Pending", AccountStatus.PENDING, null, now)
        ));
    }

    @AfterEach
    void tearDown() {
        accountProvider.clear();
        permissionPort.revokeAll();
    }

    private CareerTarget seedTarget(UUID ownerId, int rev, boolean active, JapaneseLevel jpLevel) {
        return careerTargetRepository.saveAndFlush(new CareerTarget(
                UUID.randomUUID(),
                ownerId,
                "BACKEND",
                CareerLevel.INTERN,
                jpLevel,
                "Ứng tuyển Backend Intern Nhật Bản (T009).",
                rev,
                active,
                Instant.now()
        ));
    }

    private ProfileVersion seedProfileVersion(UUID ownerId, int rev, boolean current, UUID targetId, String snapshotJson) {
        return profileVersionRepository.saveAndFlush(new ProfileVersion(
                UUID.randomUUID(),
                ownerId,
                rev,
                targetId,
                null,
                current,
                snapshotJson != null ? snapshotJson : "{}",
                Instant.now()
        ));
    }

    private ApprovedJdFixture createApprovedJdViaApi(
            UUID ownerId,
            String jdText,
            List<Map<String, Object>> approvedRequirements,
            String keyPrefix
    ) throws Exception {
        accountProvider.authenticateAs(ownerId);
        MvcResult postRes = mockMvc.perform(post("/api/v1/job-descriptions")
                        .header("Idempotency-Key", keyPrefix + "-post-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "text", jdText,
                                "taskLang", "ja",
                                "feedbackLang", "vi"
                        ))))
                .andExpect(status().isAccepted())
                .andReturn();
        JsonNode postJson = objectMapper.readTree(postRes.getResponse().getContentAsString());
        UUID v1Id = UUID.fromString(postJson.get("jdVersionId").asText());
        UUID jobId = UUID.fromString(postJson.get("jobId").asText());

        mockMvc.perform(get("/api/v1/jobs/" + jobId)).andExpect(status().isOk());

        MvcResult putRes = mockMvc.perform(put("/api/v1/job-descriptions/" + v1Id + "/requirements")
                        .header("Idempotency-Key", keyPrefix + "-approve-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", approvedRequirements))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode putJson = objectMapper.readTree(putRes.getResponse().getContentAsString());
        UUID v2Id = UUID.fromString(putJson.get("jdVersionId").asText());
        return new ApprovedJdFixture(v1Id, v2Id, putJson.get("requirements"));
    }

    @Test
    void tc051AndTc052_shouldComputeWeighted2Point5Over3And83Point3333HandleUnclearEmptyZeroAndLeaveJdProfileImmutable()
            throws Exception {
        CareerTarget targetA = seedTarget(accountAId, 1, true, JapaneseLevel.N4);
        permissionPort.grant(accountAId);

        // Dữ liệu giả riêng cho TC-051: Java xác nhận đủ + SQL chỉ xác nhận SELECT (thiếu JOIN) + PostgreSQL không được tự suy ra SQL
        ProfileVersion profileV1 = seedProfileVersion(accountAId, 1, true, targetA.getId(), "{}");
        ProfileFact javaFact = profileFactRepository.saveAndFlush(new ProfileFact(
                UUID.randomUUID(), accountAId, profileV1.getId(), "SKILL", "java-core",
                "{\"name\":\"Java\",\"detail\":\"Phát triển backend Java 21\"}",
                FactSourceType.SELF_DECLARED, null, "manual:skills", true, Instant.now()
        ));
        ProfileFact sqlSelectFact = profileFactRepository.saveAndFlush(new ProfileFact(
                UUID.randomUUID(), accountAId, profileV1.getId(), "SKILL", "sql-select",
                "{\"name\":\"SQL\",\"detail\":\"Thành thạo truy vấn SELECT cơ bản\"}",
                FactSourceType.SELF_DECLARED, null, "manual:skills", true, Instant.now()
        ));

        String tc051Jd = "Backend Intern JD for TC-051 verification.\n"
                + "[MUST]\nJava backend development is required.\n"
                + "[PREFERRED]\nSQL queries using SELECT and JOIN are preferred.\n";

        ApprovedJdFixture approved = createApprovedJdViaApi(
                accountAId,
                tc051Jd,
                List.of(
                        Map.of("category", "MUST", "text", "Yêu cầu bắt buộc Java", "quote", "Java backend development is required."),
                        Map.of("category", "PREFERRED", "text", "Ưu tiên SQL (SELECT và JOIN)", "quote", "SQL queries using SELECT and JOIN are preferred.")
                ),
                "t009-tc051"
        );

        JsonNode req0 = approved.approvedRequirements().get(0);
        JsonNode req1 = approved.approvedRequirements().get(1);

        // Gửi đúng hợp đồng API-026 (dùng id bản mới v2, KHÔNG gửi sourceRequirementId hay DTO thừa của T008)
        String matchPayload = objectMapper.writeValueAsString(Map.of(
                "profileVersionId", profileV1.getId().toString(),
                "targetId", targetA.getId().toString(),
                "requirements", List.of(
                        Map.of(
                                "id", req0.get("id").asText(),
                                "category", req0.get("category").asText(),
                                "text", req0.get("text").asText(),
                                "quote", req0.get("quote").asText()
                        ),
                        Map.of(
                                "id", req1.get("id").asText(),
                                "category", req1.get("category").asText(),
                                "text", req1.get("text").asText(),
                                "quote", req1.get("quote").asText()
                        )
                )
        ));

        MvcResult matchRes = mockMvc.perform(post("/api/v1/job-descriptions/" + approved.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-tc051-match-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(matchPayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.matchId").isNotEmpty())
                .andExpect(jsonPath("$.ruleVersion").value("jd-match-v1"))
                .andExpect(jsonPath("$.numerator").value(2.5))
                .andExpect(jsonPath("$.denominator").value(3.0))
                .andExpect(jsonPath("$.score").value(83.3333))
                .andExpect(jsonPath("$.insufficientData").value(false))
                .andExpect(jsonPath("$.metCount").value(1))
                .andExpect(jsonPath("$.partialCount").value(1))
                .andExpect(jsonPath("$.items.length()").value(2))
                .andReturn();

        JsonNode matchJson = objectMapper.readTree(matchRes.getResponse().getContentAsString());
        UUID matchId = UUID.fromString(matchJson.get("matchId").asText());

        // Đọc lại từ PostgreSQL thật: match_result & match_result_item được lưu chính xác, JD & profile nguyên vẹn
        MatchResult dbMatch = matchResultRepository.findByIdAndUserId(matchId, accountAId).orElseThrow();
        assertThat(dbMatch.getNumerator()).isEqualByComparingTo("2.5000");
        assertThat(dbMatch.getDenominator()).isEqualByComparingTo("3.0000");
        assertThat(dbMatch.getScore()).isEqualByComparingTo("83.3333");
        assertThat(dbMatch.getRuleVersion()).isEqualTo("jd-match-v1");
        assertThat(matchResultItemRepository.findAllByUserIdAndMatchResultIdOrderByPriorityRankAscSeqAsc(accountAId, matchId))
                .hasSize(2);
        assertThat(jdRequirementRepository.findAllByUserIdAndJdVersionIdOrderBySeqAsc(accountAId, approved.v2Id()))
                .hasSize(2);
        assertThat(profileFactRepository.findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(accountAId, profileV1.getId()))
                .extracting(ProfileFact::getId)
                .containsExactlyInAnyOrder(javaFact.getId(), sqlSelectFact.getId());

        // Thêm 1 mục UNCLEAR vào bộ đã duyệt (v3) -> tỷ lệ vẫn giữ nguyên 83.3333 (2.5 / 3)
        MvcResult v3Put = mockMvc.perform(put("/api/v1/job-descriptions/" + approved.v2Id() + "/requirements")
                        .header("Idempotency-Key", "t009-tc051-v3-unclear-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of(
                                Map.of("category", "MUST", "text", "Yêu cầu bắt buộc Java", "quote", "Java backend development is required."),
                                Map.of("category", "PREFERRED", "text", "Ưu tiên SQL (SELECT và JOIN)", "quote", "SQL queries using SELECT and JOIN are preferred."),
                                Map.of("category", "UNCLEAR", "text", "Mức tiếng Nhật chưa rõ", "quote", "")
                        )))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode v3Json = objectMapper.readTree(v3Put.getResponse().getContentAsString());
        UUID v3Id = UUID.fromString(v3Json.get("jdVersionId").asText());
        List<Map<String, Object>> v3ReqList = toStrictRequirementList(v3Json.get("requirements"));

        mockMvc.perform(post("/api/v1/job-descriptions/" + v3Id + "/matches")
                        .header("Idempotency-Key", "t009-tc051-v3-match-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileV1.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", v3ReqList
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numerator").value(2.5))
                .andExpect(jsonPath("$.denominator").value(3.0))
                .andExpect(jsonPath("$.score").value(83.3333))
                .andExpect(jsonPath("$.unclearCount").value(1));

        // TC-052: Chỉ có mục UNCLEAR -> score = null, insufficientData = true, có câu hỏi xác minh (không trả 0%)
        ApprovedJdFixture unclearOnly = createApprovedJdViaApi(
                accountAId,
                tc051Jd,
                List.of(Map.of("category", "UNCLEAR", "text", "Mức tiếng Nhật chưa rõ", "quote", "")),
                "t009-tc052-unclear"
        );
        mockMvc.perform(post("/api/v1/job-descriptions/" + unclearOnly.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-tc052-match-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileV1.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", toStrictRequirementList(unclearOnly.approvedRequirements())
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.numerator").value(0.0))
                .andExpect(jsonPath("$.denominator").value(0.0))
                .andExpect(jsonPath("$.score").isEmpty())
                .andExpect(jsonPath("$.insufficientData").value(true))
                .andExpect(jsonPath("$.items[0].status").value("UNCLEAR"))
                .andExpect(jsonPath("$.items[0].verificationQuestion").isNotEmpty());

        // Danh sách yêu cầu đã duyệt rỗng (0 mục) -> 201 với score = null, insufficientData = true
        ApprovedJdFixture emptyApproved = createApprovedJdViaApi(
                accountAId,
                tc051Jd,
                List.of(),
                "t009-tc052-empty"
        );
        mockMvc.perform(post("/api/v1/job-descriptions/" + emptyApproved.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-tc052-empty-match-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileV1.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", List.of()
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.score").isEmpty())
                .andExpect(jsonPath("$.insufficientData").value(true))
                .andExpect(jsonPath("$.items").isEmpty());
    }

    @Test
    void shouldRejectDraftTamperingExtraFieldsAmbiguousMissingIdCrossOwnerAndSupport100ItemsBoundary() throws Exception {
        CareerTarget targetA = seedTarget(accountAId, 1, true, JapaneseLevel.N4);
        CareerTarget targetB = seedTarget(accountBId, 1, true, JapaneseLevel.N3);
        permissionPort.grant(accountAId);
        permissionPort.grant(accountBId);

        ProfileVersion profileA = seedProfileVersion(accountAId, 1, true, targetA.getId(), "{}");
        ProfileVersion profileB = seedProfileVersion(accountBId, 1, true, targetB.getId(), "{}");

        String sampleJd = "Backend Intern JD for anti-tampering tests.\n"
                + "[MUST]\nJava backend development is required.\n"
                + "[PREFERRED]\nDocker container experience is preferred.\n";

        ApprovedJdFixture approvedA = createApprovedJdViaApi(
                accountAId,
                sampleJd,
                List.of(
                        Map.of("category", "MUST", "text", "Java bắt buộc", "quote", "Java backend development is required."),
                        Map.of("category", "PREFERRED", "text", "Docker ưu tiên", "quote", "Docker container experience is preferred.")
                ),
                "t009-tamper-a"
        );
        ApprovedJdFixture approvedB = createApprovedJdViaApi(
                accountBId,
                sampleJd,
                List.of(Map.of("category", "MUST", "text", "Java bắt buộc", "quote", "Java backend development is required.")),
                "t009-tamper-b"
        );

        accountProvider.authenticateAs(accountAId);
        JsonNode req0 = approvedA.approvedRequirements().get(0);
        JsonNode req1 = approvedA.approvedRequirements().get(1);

        // 1. Đối chiếu trên bản nháp v1 chưa duyệt -> 422 JD_VERSION_NOT_APPROVED
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v1Id() + "/matches")
                        .header("Idempotency-Key", "t009-draft-reject-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", List.of()
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("JD_VERSION_NOT_APPROVED"));

        // 2. Chặn bớt dòng (chỉ gửi 1/2 dòng đã duyệt để nâng điểm) -> 422 MATCH_REQUIREMENTS_MISMATCH
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-omit-line-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", List.of(Map.of(
                                        "id", req0.get("id").asText(),
                                        "category", "MUST",
                                        "text", "Java bắt buộc",
                                        "quote", "Java backend development is required."
                                ))
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MATCH_REQUIREMENTS_MISMATCH"));

        // 3. Chặn đổi nhóm MUST -> PREFERRED để giảm trọng số -> 422 MATCH_REQUIREMENTS_TAMPERED
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-swap-cat-0003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", List.of(
                                        Map.of("id", req0.get("id").asText(), "category", "PREFERRED", "text", "Java bắt buộc", "quote", "Java backend development is required."),
                                        Map.of("id", req1.get("id").asText(), "category", "PREFERRED", "text", "Docker ưu tiên", "quote", "Docker container experience is preferred.")
                                )
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MATCH_REQUIREMENTS_TAMPERED"));

        // 4. Chặn gửi nguyên DTO T008 có sourceRequirementId / startOffset -> 422 VALIDATION_FAILED
        Map<String, Object> t008Dto = new LinkedHashMap<>();
        t008Dto.put("id", req0.get("id").asText());
        t008Dto.put("sourceRequirementId", UUID.randomUUID().toString());
        t008Dto.put("category", "MUST");
        t008Dto.put("text", "Java bắt buộc");
        t008Dto.put("quote", "Java backend development is required.");
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-extra-dto-0004")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", List.of(t008Dto)
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.messageKey").value("jd.unknown_fields_not_allowed"));

        // 5. Chặn gửi nhầm id dòng thuộc bản nháp v1 (cùng chủ nhưng sai phiên bản) -> 422 REQUIREMENT_VERSION_MISMATCH
        List<JdRequirement> v1Reqs = jdRequirementRepository.findAllByUserIdAndJdVersionIdOrderBySeqAsc(accountAId, approvedA.v1Id());
        UUID v1ReqId = v1Reqs.get(0).getId();
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-old-req-id-0005")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", List.of(
                                        Map.of("id", v1ReqId.toString(), "category", "MUST", "text", "Java bắt buộc", "quote", "Java backend development is required."),
                                        Map.of("id", req1.get("id").asText(), "category", "PREFERRED", "text", "Docker ưu tiên", "quote", "Docker container experience is preferred.")
                                )
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("REQUIREMENT_VERSION_MISMATCH"));

        // 6. Chặn 101 dòng -> 422 VALIDATION_FAILED
        List<Map<String, Object>> reqs101 = new ArrayList<>();
        for (int i = 0; i < 101; i++) {
            reqs101.add(Map.of("category", "MUST", "text", "Item " + i, "quote", "Java backend development is required."));
        }
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-101-items-0006")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", reqs101
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("requirements"));

        // 7. Chéo chủ sở hữu (BR-004): JD của B, profile của B, target của B -> đều trả 404 RESOURCE_NOT_FOUND
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedB.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-cross-jd-0007")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", toStrictRequirementList(approvedB.approvedRequirements())
                        ))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-cross-prof-0008")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileB.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", toStrictRequirementList(approvedA.approvedRequirements())
                        ))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-cross-tgt-0009")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetB.getId().toString(),
                                "requirements", toStrictRequirementList(approvedA.approvedRequirements())
                        ))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"));

        // 8. Thiếu id nhưng xác định duy nhất -> 201 OK
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-no-id-unique-0010")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", List.of(
                                        Map.of("category", "MUST", "text", "Java bắt buộc", "quote", "Java backend development is required."),
                                        Map.of("category", "PREFERRED", "text", "Docker ưu tiên", "quote", "Docker container experience is preferred.")
                                )
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items.length()").value(2));

        // 9. Thiếu id khi có 2 dòng giống hệt nhau (không xác định duy nhất) -> 422 MATCH_REQUIREMENT_AMBIGUOUS
        ApprovedJdFixture dupApproved = createApprovedJdViaApi(
                accountAId,
                sampleJd,
                List.of(
                        Map.of("category", "MUST", "text", "Java bắt buộc", "quote", "Java backend development is required."),
                        Map.of("category", "MUST", "text", "Java bắt buộc", "quote", "Java backend development is required.")
                ),
                "t009-ambig"
        );
        mockMvc.perform(post("/api/v1/job-descriptions/" + dupApproved.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-no-id-ambig-0011")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", List.of(
                                        Map.of("category", "MUST", "text", "Java bắt buộc", "quote", "Java backend development is required."),
                                        Map.of("category", "MUST", "text", "Java bắt buộc", "quote", "Java backend development is required.")
                                )
                        ))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("MATCH_REQUIREMENT_AMBIGUOUS"));

        // 10. Biên trên 100 dòng đã duyệt -> 201 Created
        List<Map<String, Object>> reqs100 = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            reqs100.add(Map.of("category", "PREFERRED", "text", "Tiêu chí ưu tiên " + i, "quote", "Docker container experience is preferred."));
        }
        ApprovedJdFixture approved100 = createApprovedJdViaApi(accountAId, sampleJd, reqs100, "t009-100-items");
        mockMvc.perform(post("/api/v1/job-descriptions/" + approved100.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-100-match-0012")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "profileVersionId", profileA.getId().toString(),
                                "targetId", targetA.getId().toString(),
                                "requirements", toStrictRequirementList(approved100.approvedRequirements())
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items.length()").value(100))
                .andExpect(jsonPath("$.denominator").value(100.0))
                .andExpect(jsonPath("$.score").value(0.0));
    }

    @Test
    void shouldHandleIdempotencyPermissionRevocationBr033StaleAndDeletedSourceAndConcurrentSaves() throws Exception {
        CareerTarget targetA = seedTarget(accountAId, 1, true, JapaneseLevel.N4);
        CareerTarget targetB = seedTarget(accountBId, 1, true, JapaneseLevel.N3);
        permissionPort.grant(accountAId);
        permissionPort.grant(accountBId);

        ProfileVersion profileA = seedProfileVersion(accountAId, 1, true, targetA.getId(), "{}");
        ProfileFact javaFactA = profileFactRepository.saveAndFlush(new ProfileFact(
                UUID.randomUUID(), accountAId, profileA.getId(), "SKILL", "java-skill",
                "{\"name\":\"Java\"}", FactSourceType.SELF_DECLARED, null, "manual:skills", true, Instant.now()
        ));
        profileProjectRepository.saveAndFlush(new ProfileProject(
                UUID.randomUUID(), accountAId, profileA.getId(), "acad-p1", "University Web",
                ProjectCategory.ACADEMIC, 3, "Dev", "Viết giao diện bằng JavaScript", null, null, true, Instant.now()
        ));

        ProfileVersion profileB = seedProfileVersion(accountBId, 1, true, targetB.getId(), "{}");
        profileFactRepository.saveAndFlush(new ProfileFact(
                UUID.randomUUID(), accountBId, profileB.getId(), "SKILL", "docker-skill",
                "{\"name\":\"Docker\"}", FactSourceType.SELF_DECLARED, null, "manual:skills", true, Instant.now()
        ));

        String sampleJd = "Backend Intern JD for concurrency & BR-033 tests.\n"
                + "[MUST]\nJava backend development is required.\n"
                + "[PREFERRED]\nDocker container experience is preferred.\n";

        ApprovedJdFixture approvedA = createApprovedJdViaApi(
                accountAId,
                sampleJd,
                List.of(Map.of("category", "MUST", "text", "Java bắt buộc", "quote", "Java backend development is required.")),
                "t009-br033-a"
        );
        ApprovedJdFixture approvedB = createApprovedJdViaApi(
                accountBId,
                sampleJd,
                List.of(Map.of("category", "MUST", "text", "Docker bắt buộc", "quote", "Docker container experience is preferred.")),
                "t009-br033-b"
        );

        String payloadA = objectMapper.writeValueAsString(Map.of(
                "profileVersionId", profileA.getId().toString(),
                "targetId", targetA.getId().toString(),
                "requirements", toStrictRequirementList(approvedA.approvedRequirements())
        ));
        String payloadB = objectMapper.writeValueAsString(Map.of(
                "profileVersionId", profileB.getId().toString(),
                "targetId", targetB.getId().toString(),
                "requirements", toStrictRequirementList(approvedB.approvedRequirements())
        ));

        // 1. Chưa xác thực -> 401; tài khoản PENDING -> 403
        accountProvider.clear();
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-unauth-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadA))
                .andExpect(status().isUnauthorized());

        accountProvider.authenticateAs(pendingAccountId);
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", "t009-pending-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadA))
                .andExpect(status().isForbidden());

        // 2. Hai luồng đồng thời gửi CÙNG Idempotency-Key cho user A -> trả đúng cùng 1 matchId, DB chỉ ghi 1 dòng
        accountProvider.clear();
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        String sharedKeyA = "t009-concurrent-idem-a01";

        Callable<MvcResult> concurrentCallA = () -> {
            accountProvider.authenticateThreadAs(accountAId);
            try {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                                .header("Idempotency-Key", sharedKeyA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payloadA))
                        .andReturn();
            } finally {
                accountProvider.clearThread();
            }
        };

        Future<MvcResult> f1 = pool.submit(concurrentCallA);
        Future<MvcResult> f2 = pool.submit(concurrentCallA);
        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        go.countDown();
        MvcResult r1 = f1.get(15, TimeUnit.SECONDS);
        MvcResult r2 = f2.get(15, TimeUnit.SECONDS);

        assertThat(r1.getResponse().getStatus()).isEqualTo(201);
        assertThat(r2.getResponse().getStatus()).isEqualTo(201);
        UUID matchIdA1 = UUID.fromString(objectMapper.readTree(r1.getResponse().getContentAsString()).get("matchId").asText());
        UUID matchIdA2 = UUID.fromString(objectMapper.readTree(r2.getResponse().getContentAsString()).get("matchId").asText());
        assertThat(matchIdA1).isEqualTo(matchIdA2);
        assertThat(matchResultRepository.findAllByUserIdAndJdVersionIdOrderByCreatedAtDesc(accountAId, approvedA.v2Id()))
                .hasSize(1);

        // 3. Hai tài khoản khác nhau (A và B) đối chiếu đồng thời -> cả hai 201 độc lập, không rò rỉ
        CountDownLatch readyAB = new CountDownLatch(2);
        CountDownLatch goAB = new CountDownLatch(1);
        Future<MvcResult> futA = pool.submit(() -> {
            accountProvider.authenticateThreadAs(accountAId);
            try {
                readyAB.countDown();
                goAB.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                                .header("Idempotency-Key", "t009-two-users-a-0001")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payloadA))
                        .andReturn();
            } finally {
                accountProvider.clearThread();
            }
        });
        Future<MvcResult> futB = pool.submit(() -> {
            accountProvider.authenticateThreadAs(accountBId);
            try {
                readyAB.countDown();
                goAB.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(post("/api/v1/job-descriptions/" + approvedB.v2Id() + "/matches")
                                .header("Idempotency-Key", "t009-two-users-b-0002")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payloadB))
                        .andReturn();
            } finally {
                accountProvider.clearThread();
            }
        });
        assertThat(readyAB.await(5, TimeUnit.SECONDS)).isTrue();
        goAB.countDown();
        MvcResult resTwoA = futA.get(15, TimeUnit.SECONDS);
        MvcResult resTwoB = futB.get(15, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertThat(resTwoA.getResponse().getStatus()).isEqualTo(201);
        assertThat(resTwoB.getResponse().getStatus()).isEqualTo(201);
        UUID matchBId = UUID.fromString(objectMapper.readTree(resTwoB.getResponse().getContentAsString()).get("matchId").asText());
        assertThat(matchResultRepository.findByIdAndUserId(matchBId, accountAId)).isEmpty();
        assertThat(matchResultRepository.findByIdAndUserId(matchBId, accountBId)).isPresent();

        // 4. Cùng Idempotency-Key nhưng khác nội dung -> 409 IDEMPOTENCY_CONFLICT
        accountProvider.authenticateAs(accountAId);
        ProfileVersion profileA2 = seedProfileVersion(accountAId, 2, false, targetA.getId(), "{}");
        String diffPayloadA = objectMapper.writeValueAsString(Map.of(
                "profileVersionId", profileA2.getId().toString(),
                "targetId", targetA.getId().toString(),
                "requirements", toStrictRequirementList(approvedA.approvedRequirements())
        ));
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", sharedKeyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(diffPayloadA))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

        // 5. Thu hồi quyền nội dung -> phát lại cùng Idempotency-Key PHẢI trả 403, không phát lại kết quả cũ
        permissionPort.revoke(accountAId);
        mockMvc.perform(post("/api/v1/job-descriptions/" + approvedA.v2Id() + "/matches")
                        .header("Idempotency-Key", sharedKeyA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadA))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("CONTENT_PERMISSION_REQUIRED"));
        permissionPort.grant(accountAId);

        // 6. BR-033: Khi nguồn thay đổi (chốt JD v3 mới) -> kết quả match cũ (matchIdA1) báo stale & yêu cầu chạy lại
        mockMvc.perform(put("/api/v1/job-descriptions/" + approvedA.v2Id() + "/requirements")
                        .header("Idempotency-Key", "t009-br033-jd-v3-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of(
                                Map.of("category", "MUST", "text", "Java bắt buộc (bản v3)", "quote", "Java backend development is required.")
                        )))))
                .andExpect(status().isOk());

        CreateJdMatchResponse staleView = jobDescriptionUseCase.getMatchResultView(accountAId, matchIdA1);
        assertThat(staleView.stale()).isTrue();
        assertThat(staleView.rerunRequired()).isTrue();
        assertThat(staleView.staleReasons()).contains("JD_VERSION_SUPERSEDED");

        // 7. BR-033: Khi bằng chứng nguồn (javaFactA) bị xóa -> ẩn nội dung bằng chứng phụ thuộc & báo sourceDeleted
        profileFactRepository.deleteById(javaFactA.getId());
        profileFactRepository.flush();

        CreateJdMatchResponse deletedSourceView = jobDescriptionUseCase.getMatchResultView(accountAId, matchIdA1);
        assertThat(deletedSourceView.sourceDeleted()).isTrue();
        assertThat(deletedSourceView.stale()).isTrue();
        assertThat(deletedSourceView.staleReasons()).contains("EVIDENCE_SOURCE_DELETED");
        assertThat(deletedSourceView.items().get(0).hiddenDueToDeletedSource()).isTrue();
        assertThat(deletedSourceView.items().get(0).evidences()).isEmpty();

        // 8. OpenAPI nhóm 02-business-api-v1 xuất api_026
        mockMvc.perform(get("/v3/api-docs/02-business-api-v1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/job-descriptions/{id}/matches'].post.operationId").value("api_026"));
    }

    private static List<Map<String, Object>> toStrictRequirementList(JsonNode requirementsArray) {
        List<Map<String, Object>> list = new ArrayList<>();
        for (JsonNode req : requirementsArray) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", req.get("id").asText());
            item.put("category", req.get("category").asText());
            item.put("text", req.get("text").asText());
            item.put("quote", req.get("quote").asText());
            list.add(item);
        }
        return list;
    }

    private record ApprovedJdFixture(UUID v1Id, UUID v2Id, JsonNode approvedRequirements) {
    }
}
