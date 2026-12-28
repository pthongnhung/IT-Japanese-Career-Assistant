package com.ijca.modules.opportunities;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.domain.CareerLevel;
import com.ijca.modules.career.domain.CareerTarget;
import com.ijca.modules.career.domain.JapaneseLevel;
import com.ijca.modules.career.infrastructure.CareerTargetRepository;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.opportunities.api.ApproveJdRequirementsRequest;
import com.ijca.modules.opportunities.api.JdContentPermissionPort;
import com.ijca.modules.opportunities.api.JobDescriptionUseCase;
import com.ijca.modules.opportunities.api.ReviewRequirementInput;
import com.ijca.modules.opportunities.domain.JdExtractionJob;
import com.ijca.modules.opportunities.domain.JdJobState;
import com.ijca.modules.opportunities.domain.JdRequirement;
import com.ijca.modules.opportunities.domain.JdRequirementCategory;
import com.ijca.modules.opportunities.domain.JdRequirementDecision;
import com.ijca.modules.opportunities.domain.JdRequirementDecisionType;
import com.ijca.modules.opportunities.domain.JdVersion;
import com.ijca.modules.opportunities.infrastructure.JdExtractionJobRepository;
import com.ijca.modules.opportunities.infrastructure.JdRequirementDecisionRepository;
import com.ijca.modules.opportunities.infrastructure.JdRequirementRepository;
import com.ijca.modules.opportunities.infrastructure.JdVersionRepository;
import com.ijca.shared.api.CurrentAccountProvider;
import com.ijca.support.PostgresContainerSupport;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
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
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ClassPathResource;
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
 * Kiểm thử tích hợp đầy đủ cho T008 (AUX-013 PUT /api/v1/job-descriptions/{id}/requirements)
 * trên PostgreSQL 16 thật (Testcontainers cô lập + Flyway V1–V4).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.api.job-descriptions.enabled=true",
        "springdoc.api-docs.enabled=true"
})
class JdReviewApprovalApiIntegrationTest extends PostgresContainerSupport {

    @TestConfiguration
    static class StubPortsConfig {
        @Bean
        @Primary
        MutableReviewAccountProvider testReviewAccountProvider() {
            return new MutableReviewAccountProvider();
        }

        @Bean
        @Primary
        MutableReviewPermissionPort testReviewPermissionPort() {
            return new MutableReviewPermissionPort();
        }
    }

    static class MutableReviewAccountProvider implements CurrentAccountProvider {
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

    static class MutableReviewPermissionPort implements JdContentPermissionPort {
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
    private MutableReviewAccountProvider accountProvider;

    @Autowired
    private MutableReviewPermissionPort permissionPort;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CareerTargetRepository careerTargetRepository;

    @Autowired
    private JdVersionRepository jdVersionRepository;

    @Autowired
    private JdRequirementRepository jdRequirementRepository;

    @Autowired
    private JdRequirementDecisionRepository jdRequirementDecisionRepository;

    @Autowired
    private JdExtractionJobRepository jdExtractionJobRepository;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JobDescriptionUseCase jobDescriptionUseCase;

    @MockitoSpyBean
    private IdempotencyPort idempotencyPort;

    private UUID accountAId;
    private UUID accountBId;
    private UUID pendingAccountId;
    private String jdThuChoT007;

    @BeforeEach
    void setUp() throws Exception {
        reset(idempotencyPort);
        accountProvider.clear();
        permissionPort.revokeAll();

        // Khóa an toàn bắt buộc: chỉ cho phép TRUNCATE trên container Testcontainers riêng của bộ test
        assertConnectedToIsolatedTestContainer(dataSource, jdbcTemplate);
        jdbcTemplate.execute(
                "TRUNCATE TABLE idempotency_record, jd_requirement_decision, jd_extraction_job, jd_requirement, jd_version, "
                        + "profile_fact, profile_project, profile_version, career_target, preference, account CASCADE"
        );

        Instant now = Instant.now();
        accountAId = UUID.randomUUID();
        accountBId = UUID.randomUUID();
        pendingAccountId = UUID.randomUUID();

        accountRepository.saveAllAndFlush(List.of(
                new Account(accountAId, "t008-user-a@example.com", "$2a$10$demoHashT008A", AccountStatus.ACTIVE, now, now),
                new Account(accountBId, "t008-user-b@example.com", "$2a$10$demoHashT008B", AccountStatus.ACTIVE, now, now),
                new Account(pendingAccountId, "t008-pending@example.com", "$2a$10$demoHashT008Pending", AccountStatus.PENDING, null, now)
        ));

        try (InputStream is = new ClassPathResource("seed/ung-vien.json").getInputStream()) {
            JsonNode seed = objectMapper.readTree(new String(is.readAllBytes(), StandardCharsets.UTF_8));
            jdThuChoT007 = seed.get("jdThuChoT007").asText();
        }
    }

    @AfterEach
    void tearDown() {
        reset(idempotencyPort);
        accountProvider.clear();
        permissionPort.revokeAll();
    }

    private void seedActiveTarget(UUID ownerId, JapaneseLevel japaneseLevel) {
        careerTargetRepository.saveAndFlush(new CareerTarget(
                UUID.randomUUID(),
                ownerId,
                "BACKEND",
                CareerLevel.INTERN,
                japaneseLevel,
                "Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.",
                1,
                true,
                Instant.now()
        ));
    }

    private ExtractedFixture extractSampleJd(UUID ownerId, String text, String sourceUrl, String keyPrefix) throws Exception {
        accountProvider.authenticateAs(ownerId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("text", text);
        if (sourceUrl != null) {
            body.put("sourceUrl", sourceUrl);
        }
        body.put("taskLang", "ja");
        body.put("feedbackLang", "vi");

        MvcResult postRes = mockMvc.perform(post("/api/v1/job-descriptions")
                        .header("Idempotency-Key", keyPrefix + "-post-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isAccepted())
                .andReturn();

        JsonNode postJson = objectMapper.readTree(postRes.getResponse().getContentAsString());
        UUID jdVersionId = UUID.fromString(postJson.get("jdVersionId").asText());
        UUID jobId = UUID.fromString(postJson.get("jobId").asText());

        MvcResult jobRes = mockMvc.perform(get("/api/v1/jobs/" + jobId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SUCCEEDED"))
                .andReturn();

        JsonNode resultNode = objectMapper.readTree(jobRes.getResponse().getContentAsString()).get("result");
        return new ExtractedFixture(jdVersionId, jobId, resultNode.get("requirements"));
    }

    @Test
    void t007ToT008_shouldApproveEditedAndRemovedLinesCreateV2ThenV3PreserveV1AndJobUnchangedAndTraceDecisionsInDb()
            throws Exception {
        seedActiveTarget(accountAId, JapaneseLevel.N4);
        permissionPort.grant(accountAId);

        String sourceUrl = "https://careers.example.jp/jobs/backend-intern-t008";
        ExtractedFixture v1 = extractSampleJd(accountAId, jdThuChoT007, sourceUrl, "t008-flow-v1");
        assertThat(v1.requirements().size()).isEqualTo(3);

        JsonNode javaReq = v1.requirements().get(0);
        JsonNode springReq = v1.requirements().get(1);
        JsonNode n2Req = v1.requirements().get(2);

        // Chốt v2 từ v1: giữ nguyên Java (CONFIRMED), chỉnh Spring Boot thành MUST & đổi mô tả (EDITED), bỏ N2 (REMOVED)
        String putV2Payload = objectMapper.writeValueAsString(Map.of(
                "requirements", List.of(
                        Map.of(
                                "id", javaReq.get("id").asText(),
                                "category", javaReq.get("category").asText(),
                                "text", javaReq.get("text").asText(),
                                "quote", javaReq.get("quote").asText()
                        ),
                        Map.of(
                                "id", springReq.get("id").asText(),
                                "category", "MUST",
                                "text", "Kinh nghiệm thực hành Spring Boot (đã nâng lên bắt buộc)",
                                "quote", springReq.get("quote").asText()
                        )
                )
        ));

        MvcResult v2Res = mockMvc.perform(put("/api/v1/job-descriptions/" + v1.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-approve-v2-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(putV2Payload))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v2\""))
                .andExpect(jsonPath("$.rootId").value(v1.jdVersionId().toString()))
                .andExpect(jsonPath("$.parentId").value(v1.jdVersionId().toString()))
                .andExpect(jsonPath("$.rev").value(2))
                .andExpect(jsonPath("$.draft").value(false))
                .andExpect(jsonPath("$.approvedAt").isNotEmpty())
                .andExpect(jsonPath("$.originalText").value(jdThuChoT007))
                .andExpect(jsonPath("$.sourceUrl").value(sourceUrl))
                .andExpect(jsonPath("$.taskLang").value("ja"))
                .andExpect(jsonPath("$.feedbackLang").value("vi"))
                .andExpect(jsonPath("$.requirements.length()").value(2))
                .andExpect(jsonPath("$.confirmedCount").value(1))
                .andExpect(jsonPath("$.editedCount").value(1))
                .andExpect(jsonPath("$.removedCount").value(1))
                .andExpect(jsonPath("$.addedCount").value(0))
                .andReturn();

        JsonNode v2Json = objectMapper.readTree(v2Res.getResponse().getContentAsString());
        UUID v2Id = UUID.fromString(v2Json.get("jdVersionId").asText());
        UUID v2JavaId = UUID.fromString(v2Json.get("requirements").get(0).get("id").asText());

        // Đọc lại trực tiếp từ PostgreSQL trong giao dịch mới: v1 và job cũ nguyên vẹn tuyệt đối
        JdVersion dbV1 = jdVersionRepository.findByIdAndUserId(v1.jdVersionId(), accountAId).orElseThrow();
        assertThat(dbV1.getApprovedAt()).isNull();
        assertThat(dbV1.getParentId()).isNull();
        assertThat(dbV1.getRev()).isEqualTo(1);
        assertThat(dbV1.getOriginalText()).isEqualTo(jdThuChoT007);

        List<JdRequirement> dbV1Reqs = jdRequirementRepository
                .findAllByUserIdAndJdVersionIdOrderBySeqAsc(accountAId, v1.jdVersionId());
        assertThat(dbV1Reqs).hasSize(3);
        assertThat(dbV1Reqs).allSatisfy(r -> assertThat(r.isDraft()).isTrue());

        JdExtractionJob dbJob = jdExtractionJobRepository.findByIdAndUserId(v1.jobId(), accountAId).orElseThrow();
        assertThat(dbJob.getJdVersionId()).isEqualTo(v1.jdVersionId());
        assertThat(dbJob.getState()).isEqualTo(JdJobState.SUCCEEDED);

        // Đọc lại v2 & bảng quyết định từ PostgreSQL
        JdVersion dbV2 = jdVersionRepository.findByIdAndUserId(v2Id, accountAId).orElseThrow();
        assertThat(dbV2.getRootId()).isEqualTo(v1.jdVersionId());
        assertThat(dbV2.getParentId()).isEqualTo(v1.jdVersionId());
        assertThat(dbV2.getRev()).isEqualTo(2);
        assertThat(dbV2.getApprovedAt()).isNotNull();
        assertThat(dbV2.getOriginalText()).isEqualTo(jdThuChoT007);
        assertThat(dbV2.getSourceUrl()).isEqualTo(sourceUrl);

        List<JdRequirement> dbV2Reqs = jdRequirementRepository
                .findAllByUserIdAndJdVersionIdOrderBySeqAsc(accountAId, v2Id);
        assertThat(dbV2Reqs).hasSize(2);
        assertThat(dbV2Reqs).allSatisfy(r -> {
            assertThat(r.isDraft()).isFalse();
            assertThat(jdThuChoT007.substring(r.getStartOffset(), r.getEndOffset())).isEqualTo(r.getQuote());
        });
        assertThat(dbV2Reqs.get(0).getSourceRequirementId()).isEqualTo(UUID.fromString(javaReq.get("id").asText()));
        assertThat(dbV2Reqs.get(1).getSourceRequirementId()).isEqualTo(UUID.fromString(springReq.get("id").asText()));

        List<JdRequirementDecision> dbV2Decisions = jdRequirementDecisionRepository
                .findAllByUserIdAndJdVersionIdOrderBySeqAsc(accountAId, v2Id);
        assertThat(dbV2Decisions).hasSize(3);
        assertThat(dbV2Decisions.get(0).getDecision()).isEqualTo(JdRequirementDecisionType.CONFIRMED);
        assertThat(dbV2Decisions.get(0).getSourceRequirementId()).isEqualTo(UUID.fromString(javaReq.get("id").asText()));
        assertThat(dbV2Decisions.get(1).getDecision()).isEqualTo(JdRequirementDecisionType.EDITED);
        assertThat(dbV2Decisions.get(1).getSourceRequirementId()).isEqualTo(UUID.fromString(springReq.get("id").asText()));
        assertThat(dbV2Decisions.get(2).getDecision()).isEqualTo(JdRequirementDecisionType.REMOVED);
        assertThat(dbV2Decisions.get(2).getSourceRequirementId()).isEqualTo(UUID.fromString(n2Req.get("id").asText()));
        assertThat(dbV2Decisions.get(2).getTargetRequirementId()).isNull();

        // Chốt tiếp v3 dựa trên {id} = v2Id (xác minh ý nghĩa {id} khi rev > 1)
        String putV3Payload = objectMapper.writeValueAsString(Map.of(
                "requirements", List.of(
                        Map.of(
                                "id", v2JavaId.toString(),
                                "category", "MUST",
                                "text", "Kiến thức nền tảng về Java (bản v3)",
                                "quote", javaReq.get("quote").asText()
                        )
                )
        ));

        MvcResult v3Res = mockMvc.perform(put("/api/v1/job-descriptions/" + v2Id + "/requirements")
                        .header("Idempotency-Key", "t008-approve-v3-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(putV3Payload))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v3\""))
                .andExpect(jsonPath("$.rootId").value(v1.jdVersionId().toString()))
                .andExpect(jsonPath("$.parentId").value(v2Id.toString()))
                .andExpect(jsonPath("$.rev").value(3))
                .andExpect(jsonPath("$.editedCount").value(1))
                .andExpect(jsonPath("$.removedCount").value(1))
                .andReturn();

        UUID v3Id = UUID.fromString(objectMapper.readTree(v3Res.getResponse().getContentAsString())
                .get("jdVersionId").asText());
        assertThat(jdVersionRepository.findAllByUserIdAndRootIdOrderByRevAsc(accountAId, v1.jdVersionId()))
                .extracting(JdVersion::getId)
                .containsExactly(v1.jdVersionId(), v2Id, v3Id);

        // T008-L04: Đọc lại toàn bộ phiên bản v2, dòng yêu cầu v2 và quyết định v2 sau khi tạo v3 -> xác minh v2 hoàn toàn bất biến
        JdVersion dbV2AfterV3 = jdVersionRepository.findByIdAndUserId(v2Id, accountAId).orElseThrow();
        assertThat(dbV2AfterV3.getRootId()).isEqualTo(v1.jdVersionId());
        assertThat(dbV2AfterV3.getParentId()).isEqualTo(v1.jdVersionId());
        assertThat(dbV2AfterV3.getRev()).isEqualTo(2);
        assertThat(dbV2AfterV3.getApprovedAt()).isEqualTo(dbV2.getApprovedAt());
        assertThat(dbV2AfterV3.getOriginalText()).isEqualTo(jdThuChoT007);

        List<JdRequirement> dbV2ReqsAfterV3 = jdRequirementRepository
                .findAllByUserIdAndJdVersionIdOrderBySeqAsc(accountAId, v2Id);
        assertThat(dbV2ReqsAfterV3).hasSize(2);
        assertThat(dbV2ReqsAfterV3.get(0).getId()).isEqualTo(v2JavaId);
        assertThat(dbV2ReqsAfterV3.get(0).getCriterion()).isEqualTo(dbV2Reqs.get(0).getCriterion());
        assertThat(dbV2ReqsAfterV3.get(0).isDraft()).isFalse();
        assertThat(dbV2ReqsAfterV3.get(1).getCriterion())
                .isEqualTo("Kinh nghiệm thực hành Spring Boot (đã nâng lên bắt buộc)");
        assertThat(dbV2ReqsAfterV3.get(1).getCategory()).isEqualTo(JdRequirementCategory.MUST);

        List<JdRequirementDecision> dbV2DecisionsAfterV3 = jdRequirementDecisionRepository
                .findAllByUserIdAndJdVersionIdOrderBySeqAsc(accountAId, v2Id);
        assertThat(dbV2DecisionsAfterV3)
                .extracting(JdRequirementDecision::getDecision)
                .containsExactly(
                        JdRequirementDecisionType.CONFIRMED,
                        JdRequirementDecisionType.EDITED,
                        JdRequirementDecisionType.REMOVED
                );
    }

    @Test
    void tc050AndRepeatedEmoji_shouldKeepUnclearEmptyQuoteNullOffsetPreserveExactRepeatedOffsetsAndRejectUnclearWithoutQuotePromotedToMust()
            throws Exception {
        seedActiveTarget(accountAId, JapaneseLevel.N2);
        permissionPort.grant(accountAId);

        String repeatedEmojiJd = "  [MUST]\nJava backend development.\n[PREFERRED]\nJava backend development.\nDocker & PostgreSQL 🚀🇯🇵  ";
        ExtractedFixture v1 = extractSampleJd(accountAId, repeatedEmojiJd, null, "t008-tc050-repeat");

        JsonNode firstJava = null;
        JsonNode secondJava = null;
        JsonNode unclearJp = null;
        for (JsonNode req : v1.requirements()) {
            if ("JAVA".equals(req.path("skillCode").asText())) {
                if (firstJava == null) firstJava = req;
                else secondJava = req;
            }
            if ("JAPANESE_LEVEL".equals(req.path("skillCode").asText())) {
                unclearJp = req;
            }
        }
        assertThat(firstJava).isNotNull();
        assertThat(secondJava).isNotNull();
        assertThat(unclearJp).isNotNull();

        // Nâng UNCLEAR thiếu chứng cứ (quote = "") lên MUST -> phải bị từ chối 422
        String invalidPromotePayload = objectMapper.writeValueAsString(Map.of(
                "requirements", List.of(Map.of(
                        "id", unclearJp.get("id").asText(),
                        "category", "MUST",
                        "text", "JLPT N2",
                        "quote", ""
                ))
        ));
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-tc050-promote-bad-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidPromotePayload))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        // Chốt hợp lệ: giữ đúng 2 câu lặp (khác startOffset/endOffset) + mục UNCLEAR quote rỗng, offset null (không tự gán N2)
        String validPayload = objectMapper.writeValueAsString(Map.of(
                "requirements", List.of(
                        Map.of(
                                "id", firstJava.get("id").asText(),
                                "category", "MUST",
                                "text", firstJava.get("text").asText(),
                                "quote", firstJava.get("quote").asText()
                        ),
                        Map.of(
                                "id", secondJava.get("id").asText(),
                                "category", "PREFERRED",
                                "text", secondJava.get("text").asText(),
                                "quote", secondJava.get("quote").asText()
                        ),
                        Map.of(
                                "id", unclearJp.get("id").asText(),
                                "category", "UNCLEAR",
                                "text", unclearJp.get("text").asText(),
                                "quote", ""
                        )
                )
        ));

        MvcResult res = mockMvc.perform(put("/api/v1/job-descriptions/" + v1.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-tc050-repeat-ok-02")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalText").value(repeatedEmojiJd))
                .andReturn();

        JsonNode reqs = objectMapper.readTree(res.getResponse().getContentAsString()).get("requirements");
        assertThat(reqs.get(0).get("startOffset").asInt()).isEqualTo(firstJava.get("startOffset").asInt());
        assertThat(reqs.get(1).get("startOffset").asInt()).isEqualTo(secondJava.get("startOffset").asInt());
        assertThat(reqs.get(1).get("startOffset").asInt()).isGreaterThan(reqs.get(0).get("endOffset").asInt());
        assertThat(reqs.get(2).get("category").asText()).isEqualTo("UNCLEAR");
        assertThat(reqs.get(2).get("quote").asText()).isEmpty();
        assertThat(reqs.get(2).path("startOffset").isNull()).isTrue();
        assertThat(reqs.get(2).path("endOffset").isNull()).isTrue();
    }

    @Test
    void shouldValidate0And100And101ItemsStrictSchemaDuplicateIdsWrongVersionCrossOwnerAndBadQuote() throws Exception {
        seedActiveTarget(accountAId, JapaneseLevel.N4);
        seedActiveTarget(accountBId, JapaneseLevel.N3);
        permissionPort.grant(accountAId);
        permissionPort.grant(accountBId);

        ExtractedFixture v1A = extractSampleJd(accountAId, jdThuChoT007, null, "t008-val-a1");
        ExtractedFixture otherJdA = extractSampleJd(accountAId, jdThuChoT007 + " Docker経験も歓迎します。", null, "t008-val-a2");
        ExtractedFixture v1B = extractSampleJd(accountBId, jdThuChoT007, null, "t008-val-b1");

        accountProvider.authenticateAs(accountAId);
        String validQuote = v1A.requirements().get(0).get("quote").asText();
        String validId = v1A.requirements().get(0).get("id").asText();

        // 1a. Trường lạ cấp phần tử vi phạm schema Requirement (status, draft) -> 422
        Map<String, Object> extraItem = new LinkedHashMap<>();
        extraItem.put("id", validId);
        extraItem.put("category", "MUST");
        extraItem.put("text", "Java");
        extraItem.put("quote", validQuote);
        extraItem.put("status", "CONFIRMED");
        extraItem.put("draft", false);
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1A.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-val-extra-field-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of(extraItem)))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.messageKey").value("jd.unknown_fields_not_allowed"));

        // 1b. T008-L04: Trường ownerId thừa cấp root vi phạm additionalProperties: false -> 422
        Map<String, Object> extraRootBody = new LinkedHashMap<>();
        extraRootBody.put("requirements", List.of(
                Map.of("id", validId, "category", "MUST", "text", "Java", "quote", validQuote)
        ));
        extraRootBody.put("ownerId", accountBId.toString());
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1A.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-val-extra-root-01b")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(extraRootBody)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.messageKey").value("jd.unknown_fields_not_allowed"))
                .andExpect(jsonPath("$.fields[0]").value("ownerId"));

        // 2. ID trùng lặp trong cùng request -> 422
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1A.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-val-dup-id-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of(
                                Map.of("id", validId, "category", "MUST", "text", "Java 1", "quote", validQuote),
                                Map.of("id", validId, "category", "MUST", "text", "Java 2", "quote", validQuote)
                        )))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.messageKey").value("jd.requirement.duplicate_id"));

        // 3. ID dòng thuộc phiên bản JD khác của cùng chủ -> 422 REQUIREMENT_VERSION_MISMATCH
        String otherVersionReqId = otherJdA.requirements().get(0).get("id").asText();
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1A.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-val-wrong-ver-0003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of(
                                Map.of("id", otherVersionReqId, "category", "MUST", "text", "Java", "quote", validQuote)
                        )))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("REQUIREMENT_VERSION_MISMATCH"));

        // 4. ID phiên bản hoặc ID dòng thuộc tài khoản khác (BR-004) & UUID hoàn toàn không tồn tại -> cùng trả 404 RESOURCE_NOT_FOUND
        UUID randomMissingVersionId = UUID.randomUUID();
        UUID randomMissingReqId = UUID.randomUUID();

        mockMvc.perform(put("/api/v1/job-descriptions/" + v1B.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-val-cross-ver-0004")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of()))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.messageKey").value("jd.not_found"));

        mockMvc.perform(put("/api/v1/job-descriptions/" + randomMissingVersionId + "/requirements")
                        .header("Idempotency-Key", "t008-val-missing-ver-04b")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of()))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.messageKey").value("jd.not_found"));

        String reqIdOfB = v1B.requirements().get(0).get("id").asText();
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1A.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-val-cross-req-0005")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of(
                                Map.of("id", reqIdOfB, "category", "MUST", "text", "Java", "quote", validQuote)
                        )))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.messageKey").value("jd.requirement.not_found"));

        // T008-L04: Đối chứng UUID dòng không tồn tại trả cùng 404 (không phân biệt với ID thuộc người khác)
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1A.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-val-missing-req-05b")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of(
                                Map.of("id", randomMissingReqId.toString(), "category", "MUST", "text", "Java", "quote", validQuote)
                        )))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.messageKey").value("jd.requirement.not_found"));

        // 5. Trích dẫn bịa đặt không có trong JD gốc -> 422
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1A.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-val-bad-quote-0006")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of(
                                Map.of("id", validId, "category", "MUST", "text", "Kubernetes", "quote", "Kubernetes必須")
                        )))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.messageKey").value("jd.requirement.quote_not_found"));

        // 6. 101 dòng -> 422
        List<Map<String, Object>> items101 = new ArrayList<>();
        for (int i = 0; i < 101; i++) {
            items101.add(Map.of("category", "MUST", "text", "Item " + i, "quote", validQuote));
        }
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1A.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-val-101-items-0007")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", items101))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("requirements"));

        // 7. 0 dòng (bỏ toàn bộ) -> 200 OK, tạo v2 rỗng & ghi nhận 3 dòng REMOVED
        MvcResult zeroRes = mockMvc.perform(put("/api/v1/job-descriptions/" + v1A.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-val-0-items-0008")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rev").value(2))
                .andExpect(jsonPath("$.requirements").isEmpty())
                .andExpect(jsonPath("$.removedCount").value(3))
                .andReturn();
        UUID v2AId = UUID.fromString(objectMapper.readTree(zeroRes.getResponse().getContentAsString())
                .get("jdVersionId").asText());

        // 8. 100 dòng (biên trên hợp lệ) trên v2 -> 200 OK tạo v3
        List<Map<String, Object>> items100 = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            items100.add(Map.of("category", "MUST", "text", "Approved item " + i, "quote", validQuote));
        }
        mockMvc.perform(put("/api/v1/job-descriptions/" + v2AId + "/requirements")
                        .header("Idempotency-Key", "t008-val-100-items-0009")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", items100))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rev").value(3))
                .andExpect(jsonPath("$.requirements.length()").value(100))
                .andExpect(jsonPath("$.addedCount").value(100));
    }

    @Test
    void shouldEnforcePermissionsBeforeIdempotencyReplayHandle409And412RollbackAtomicallyAndSerializeConcurrentSaves()
            throws Exception {
        seedActiveTarget(accountAId, JapaneseLevel.N4);
        permissionPort.grant(accountAId);
        ExtractedFixture v1 = extractSampleJd(accountAId, jdThuChoT007, null, "t008-sec-v1");

        String validQuote = v1.requirements().get(0).get("quote").asText();
        String validId = v1.requirements().get(0).get("id").asText();
        String payload1 = objectMapper.writeValueAsString(Map.of(
                "requirements", List.of(Map.of("id", validId, "category", "MUST", "text", "Java A", "quote", validQuote))
        ));
        String payload2 = objectMapper.writeValueAsString(Map.of(
                "requirements", List.of(Map.of("id", validId, "category", "PREFERRED", "text", "Java B", "quote", validQuote))
        ));

        // 1. Chưa xác thực -> 401; tài khoản PENDING -> 403
        accountProvider.clear();
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-sec-unauth-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload1))
                .andExpect(status().isUnauthorized());

        accountProvider.authenticateAs(pendingAccountId);
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", "t008-sec-pending-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload1))
                .andExpect(status().isForbidden());

        // 2. Rollback nguyên tử khi lưu IdempotencyRecord thất bại -> không để sót v2, requirement mới hay decision nào trong DB (đồng nhất T006)
        // T008-L04: Xác nhận jobDescriptionUseCase là Spring AOP proxy quản lý @Transactional thực tế
        assertThat(AopUtils.isAopProxy(jobDescriptionUseCase)).isTrue();

        accountProvider.authenticateAs(accountAId);
        doThrow(new DataRetrievalFailureException("Simulated storage outage"))
                .when(idempotencyPort).storeRecord(any());

        ApproveJdRequirementsRequest rollbackReq = new ApproveJdRequirementsRequest(List.of(
                new ReviewRequirementInput(UUID.fromString(validId), "MUST", "Java A", validQuote)
        ));
        assertThatThrownBy(() -> jobDescriptionUseCase.approveJobDescriptionRequirements(
                accountAId,
                v1.jdVersionId(),
                rollbackReq,
                "t008-sec-rollback-0003",
                null
        )).isInstanceOf(DataRetrievalFailureException.class);
        reset(idempotencyPort);

        // Xác minh rollback qua JDBC trực tiếp ngoài JPA/Hibernate persistence context
        Integer jdbcVersionCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM jd_version WHERE root_id = ? AND user_id = ?",
                Integer.class,
                v1.jdVersionId(),
                accountAId
        );
        Integer jdbcApprovedVersionCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM jd_version WHERE root_id = ? AND approved_at IS NOT NULL",
                Integer.class,
                v1.jdVersionId()
        );
        Integer jdbcRequirementCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM jd_requirement WHERE user_id = ?",
                Integer.class,
                accountAId
        );
        Integer jdbcDecisionCount = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM jd_requirement_decision",
                Integer.class
        );
        assertThat(jdbcVersionCount).isEqualTo(1);
        assertThat(jdbcApprovedVersionCount).isZero();
        assertThat(jdbcRequirementCount).isEqualTo(3);
        assertThat(jdbcDecisionCount).isZero();

        List<JdVersion> versionsAfterRollback = jdVersionRepository
                .findAllByUserIdAndRootIdOrderByRevAsc(accountAId, v1.jdVersionId());
        assertThat(versionsAfterRollback).hasSize(1);
        assertThat(versionsAfterRollback.get(0).getId()).isEqualTo(v1.jdVersionId());
        assertThat(versionsAfterRollback.get(0).getApprovedAt()).isNull();
        assertThat(jdRequirementRepository.findAllByUserIdAndJdVersionIdOrderBySeqAsc(accountAId, v1.jdVersionId()))
                .hasSize(3);
        assertThat(jdRequirementDecisionRepository.count()).isZero();

        // 3. Ghi đồng thời 2 luồng trên cùng v1 với 2 Idempotency-Key khác nhau -> đúng 1 thành công (200) và 1 xung đột (409)
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);

        Callable<Integer> task1 = () -> {
            ready.countDown();
            go.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(put("/api/v1/job-descriptions/" + v1.jdVersionId() + "/requirements")
                            .header("Idempotency-Key", "t008-concurrent-key-0001")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload1))
                    .andReturn().getResponse().getStatus();
        };
        Callable<Integer> task2 = () -> {
            ready.countDown();
            go.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(put("/api/v1/job-descriptions/" + v1.jdVersionId() + "/requirements")
                            .header("Idempotency-Key", "t008-concurrent-key-0002")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(payload2))
                    .andReturn().getResponse().getStatus();
        };

        Future<Integer> f1 = pool.submit(task1);
        Future<Integer> f2 = pool.submit(task2);
        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        go.countDown();
        List<Integer> statuses = List.of(f1.get(15, TimeUnit.SECONDS), f2.get(15, TimeUnit.SECONDS));
        pool.shutdownNow();

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        List<JdVersion> versionsAfterRace = jdVersionRepository
                .findAllByUserIdAndRootIdOrderByRevAsc(accountAId, v1.jdVersionId());
        assertThat(versionsAfterRace).hasSize(2);

        String winningKey = statuses.get(0) == 200 ? "t008-concurrent-key-0001" : "t008-concurrent-key-0002";
        String winningPayload = statuses.get(0) == 200 ? payload1 : payload2;
        String losingPayload = statuses.get(0) == 200 ? payload2 : payload1;

        // 4. Retry Idempotency-Key đã thắng với cùng nội dung -> phát lại 200, không tạo v3
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", winningKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(winningPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rev").value(2));
        assertThat(jdVersionRepository.findAllByUserIdAndRootIdOrderByRevAsc(accountAId, v1.jdVersionId()))
                .hasSize(2);

        // 5. Cùng khóa nhưng khác nội dung -> 409 IDEMPOTENCY_CONFLICT
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", winningKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(losingPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

        // 6. Gửi kèm If-Match sai ETag (BR-030 tùy chọn) -> 412 VERSION_CONFLICT
        UUID v2Id = versionsAfterRace.get(1).getId();
        mockMvc.perform(put("/api/v1/job-descriptions/" + v2Id + "/requirements")
                        .header("Idempotency-Key", "t008-if-match-stale-0001")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("requirements", List.of()))))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));

        // 7. Thu hồi quyền nội dung -> phát lại đúng khóa đã thắng PHẢI trả 403, KHÔNG phát lại kết quả cũ
        permissionPort.revoke(accountAId);
        mockMvc.perform(put("/api/v1/job-descriptions/" + v1.jdVersionId() + "/requirements")
                        .header("Idempotency-Key", winningKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(winningPayload))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("CONTENT_PERMISSION_REQUIRED"));

        // 8. OpenAPI nhóm 02-business-api-v1 xuất aux_013
        mockMvc.perform(get("/v3/api-docs/02-business-api-v1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/job-descriptions/{id}/requirements'].put.operationId").value("aux_013"));
    }

    @Test
    void shouldAllowTwoDifferentAccountsToApproveIndependentJdsConcurrentlyWithoutCrossOwnerLeakage() throws Exception {
        seedActiveTarget(accountAId, JapaneseLevel.N4);
        seedActiveTarget(accountBId, JapaneseLevel.N3);
        permissionPort.grant(accountAId);
        permissionPort.grant(accountBId);

        ExtractedFixture v1A = extractSampleJd(accountAId, jdThuChoT007, null, "t008-multi-user-a");
        ExtractedFixture v1B = extractSampleJd(accountBId, jdThuChoT007, null, "t008-multi-user-b");
        accountProvider.clear();

        String quoteA = v1A.requirements().get(0).get("quote").asText();
        String reqIdA = v1A.requirements().get(0).get("id").asText();
        String quoteB = v1B.requirements().get(1).get("quote").asText();
        String reqIdB = v1B.requirements().get(1).get("id").asText();

        String payloadA = objectMapper.writeValueAsString(Map.of(
                "requirements", List.of(Map.of(
                        "id", reqIdA,
                        "category", "MUST",
                        "text", "User A approved Java criterion",
                        "quote", quoteA
                ))
        ));
        String payloadB = objectMapper.writeValueAsString(Map.of(
                "requirements", List.of(Map.of(
                        "id", reqIdB,
                        "category", "PREFERRED",
                        "text", "User B approved Spring Boot criterion",
                        "quote", quoteB
                ))
        ));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);

        Callable<MvcResult> taskUserA = () -> {
            accountProvider.authenticateThreadAs(accountAId);
            try {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(put("/api/v1/job-descriptions/" + v1A.jdVersionId() + "/requirements")
                                .header("Idempotency-Key", "t008-two-users-key-a-0001")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payloadA))
                        .andReturn();
            } finally {
                accountProvider.clearThread();
            }
        };
        Callable<MvcResult> taskUserB = () -> {
            accountProvider.authenticateThreadAs(accountBId);
            try {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                return mockMvc.perform(put("/api/v1/job-descriptions/" + v1B.jdVersionId() + "/requirements")
                                .header("Idempotency-Key", "t008-two-users-key-b-0002")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payloadB))
                        .andReturn();
            } finally {
                accountProvider.clearThread();
            }
        };

        Future<MvcResult> futureA = pool.submit(taskUserA);
        Future<MvcResult> futureB = pool.submit(taskUserB);
        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        go.countDown();

        MvcResult resA = futureA.get(15, TimeUnit.SECONDS);
        MvcResult resB = futureB.get(15, TimeUnit.SECONDS);
        pool.shutdownNow();

        assertThat(resA.getResponse().getStatus()).isEqualTo(200);
        assertThat(resB.getResponse().getStatus()).isEqualTo(200);

        JsonNode jsonA = objectMapper.readTree(resA.getResponse().getContentAsString());
        JsonNode jsonB = objectMapper.readTree(resB.getResponse().getContentAsString());
        UUID v2AId = UUID.fromString(jsonA.get("jdVersionId").asText());
        UUID v2BId = UUID.fromString(jsonB.get("jdVersionId").asText());
        assertThat(v2AId).isNotEqualTo(v2BId);

        // Xác minh cô lập chủ sở hữu hoàn toàn trong PostgreSQL sau lưu đồng thời
        assertThat(jdVersionRepository.findByIdAndUserId(v2AId, accountAId)).isPresent();
        assertThat(jdVersionRepository.findByIdAndUserId(v2AId, accountBId)).isEmpty();
        assertThat(jdVersionRepository.findByIdAndUserId(v2BId, accountBId)).isPresent();
        assertThat(jdVersionRepository.findByIdAndUserId(v2BId, accountAId)).isEmpty();

        List<JdRequirement> reqsA = jdRequirementRepository.findAllByUserIdAndJdVersionIdOrderBySeqAsc(accountAId, v2AId);
        List<JdRequirement> reqsB = jdRequirementRepository.findAllByUserIdAndJdVersionIdOrderBySeqAsc(accountBId, v2BId);
        assertThat(reqsA).hasSize(1);
        assertThat(reqsA.get(0).getCriterion()).isEqualTo("User A approved Java criterion");
        assertThat(reqsA.get(0).getUserId()).isEqualTo(accountAId);
        assertThat(reqsB).hasSize(1);
        assertThat(reqsB.get(0).getCriterion()).isEqualTo("User B approved Spring Boot criterion");
        assertThat(reqsB.get(0).getUserId()).isEqualTo(accountBId);
    }

    private record ExtractedFixture(UUID jdVersionId, UUID jobId, JsonNode requirements) {
    }
}
