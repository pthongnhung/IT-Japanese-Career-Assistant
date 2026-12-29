package com.ijca.modules.documents;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.domain.FactSourceType;
import com.ijca.modules.career.domain.ProfileFact;
import com.ijca.modules.career.domain.ProfileProject;
import com.ijca.modules.career.domain.ProfileVersion;
import com.ijca.modules.career.domain.ProjectCategory;
import com.ijca.modules.career.infrastructure.ProfileFactRepository;
import com.ijca.modules.career.infrastructure.ProfileProjectRepository;
import com.ijca.modules.career.infrastructure.ProfileVersionRepository;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.opportunities.domain.JdRequirement;
import com.ijca.modules.opportunities.domain.JdRequirementCategory;
import com.ijca.modules.opportunities.domain.JdVersion;
import com.ijca.modules.opportunities.infrastructure.JdRequirementRepository;
import com.ijca.modules.opportunities.infrastructure.JdVersionRepository;
import com.ijca.shared.api.CurrentAccountProvider;
import com.ijca.support.PostgresContainerSupport;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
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
 * Kiểm thử tích hợp đầy đủ cho T010 (FR-CV-003, UC-008, API-019, AUX-009, AUX-026,
 * BR-004, BR-007, BR-008, BR-016, TC-037, TC-038) trên PostgreSQL 16 thật (Testcontainers cô lập + Flyway V1–V6).
 * Toàn bộ dữ liệu là dữ liệu giả tạo riêng trong mỗi test, tuyệt đối không chạm ijca_db cục bộ.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.api.cvs.enabled=true",
        "springdoc.api-docs.enabled=true"
})
class CvApiIntegrationTest extends PostgresContainerSupport {

    private static final UUID TEMPLATE_BILINGUAL_ID = UUID.fromString("00000000-0000-4000-a000-000000000001");
    private static final UUID TEMPLATE_RIREKISHO_JA_ID = UUID.fromString("00000000-0000-4000-a000-000000000002");
    private static final UUID TEMPLATE_SHOKUMU_JA_ID = UUID.fromString("00000000-0000-4000-a000-000000000003");
    private static final UUID TEMPLATE_DEPRECATED_ID = UUID.fromString("00000000-0000-4000-a000-000000000004");

    @TestConfiguration
    static class StubAccountConfig {
        @Bean
        @Primary
        MutableCvAccountProvider testCvAccountProvider() {
            return new MutableCvAccountProvider();
        }
    }

    static class MutableCvAccountProvider implements CurrentAccountProvider {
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
    private DataSource dataSource;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MutableCvAccountProvider accountProvider;

    @Autowired
    private AccountRepository accountRepository;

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

    private UUID ownerId;
    private UUID otherUserId;
    private UUID pendingUserId;

    @BeforeEach
    void setUp() {
        assertConnectedToIsolatedTestContainer(dataSource, jdbcTemplate);
        ownerId = createAccount("t010-u1-" + UUID.randomUUID() + "@example.invalid", AccountStatus.ACTIVE, Instant.now());
        otherUserId = createAccount("t010-u2-" + UUID.randomUUID() + "@example.invalid", AccountStatus.ACTIVE, Instant.now());
        pendingUserId = createAccount("t010-pending-" + UUID.randomUUID() + "@example.invalid", AccountStatus.PENDING, null);
        accountProvider.authenticateAs(ownerId);
    }

    @AfterEach
    void tearDown() {
        accountProvider.clear();
    }

    @Test
    void tc037_createTwoCvsForTwoJdsAndCopyIndependently_preservesOriginalCvUnchanged() throws Exception {
        UUID profileVersionId = seedRichProfile(ownerId);
        UUID jd1Id = seedApprovedJd(ownerId, "Java Backend Engineer - Tokyo", "MUST: Java 21 / Spring Boot");
        UUID jd2Id = seedApprovedJd(ownerId, "BrSE Java Fukuoka", "MUST: SQL PostgreSQL / Japanese N3");

        // 1. Tạo CV 1 gắn JD 1
        Map<String, Object> body1 = new LinkedHashMap<>();
        body1.put("name", "CV Java Backend — Công ty A");
        body1.put("profileVersionId", profileVersionId.toString());
        body1.put("templateId", TEMPLATE_BILINGUAL_ID.toString());
        body1.put("taskLang", "vi");
        body1.put("jdVersionId", jd1Id.toString());

        MvcResult res1 = mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-tc037-cv1-key-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cvId").isNotEmpty())
                .andExpect(jsonPath("$.versionId").isNotEmpty())
                .andExpect(jsonPath("$.rev").value(1))
                .andExpect(jsonPath("$.name").value("CV Java Backend — Công ty A"))
                .andExpect(jsonPath("$.jdVersionId").value(jd1Id.toString()))
                .andExpect(jsonPath("$.parentId").isEmpty())
                .andExpect(jsonPath("$.copiedFromCvId").isEmpty())
                .andReturn();

        JsonNode cv1Json = objectMapper.readTree(res1.getResponse().getContentAsString());
        UUID cv1Id = UUID.fromString(cv1Json.get("cvId").asText());
        UUID cv1VersionId = UUID.fromString(cv1Json.get("versionId").asText());

        // Chụp trạng thái DB gốc của CV 1 để đối chiếu sau khi tạo CV 2 và bản sao CV 3
        Map<String, Object> cv1RowBefore = jdbcTemplate.queryForMap(
                "SELECT id, name, current_version_id, updated_at FROM cv WHERE id = ?", cv1Id);
        Map<String, Object> cv1VersionBefore = jdbcTemplate.queryForMap(
                "SELECT id, cv_id, rev, parent_id, jd_version_id, template_id, task_lang, content::text AS content_text FROM cv_version WHERE id = ?",
                cv1VersionId);

        // 2. Tạo CV 2 gắn JD 2
        Map<String, Object> body2 = new LinkedHashMap<>();
        body2.put("name", "履歴書 — 福岡BrSE案件");
        body2.put("profileVersionId", profileVersionId.toString());
        body2.put("templateId", TEMPLATE_RIREKISHO_JA_ID.toString());
        body2.put("taskLang", "ja");
        body2.put("jdVersionId", jd2Id.toString());

        MvcResult res2 = mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-tc037-cv2-key-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskLang").value("ja"))
                .andExpect(jsonPath("$.jdVersionId").value(jd2Id.toString()))
                .andReturn();

        JsonNode cv2Json = objectMapper.readTree(res2.getResponse().getContentAsString());
        UUID cv2Id = UUID.fromString(cv2Json.get("cvId").asText());
        assertThat(cv2Id).isNotEqualTo(cv1Id);

        // 3. Sao chép CV 1 sang CV 3 độc lập cho JD 2 bằng parentId = cv1VersionId
        Map<String, Object> copyBody = new LinkedHashMap<>();
        copyBody.put("name", "CV Java Backend — Bản sao Công ty B");
        copyBody.put("profileVersionId", profileVersionId.toString());
        copyBody.put("templateId", TEMPLATE_SHOKUMU_JA_ID.toString());
        copyBody.put("taskLang", "ja");
        copyBody.put("jdVersionId", jd2Id.toString());
        copyBody.put("parentId", cv1VersionId.toString());

        MvcResult res3 = mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-tc037-copy-key-0003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(copyBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rev").value(1))
                .andExpect(jsonPath("$.parentId").value(cv1VersionId.toString()))
                .andExpect(jsonPath("$.copiedFromCvId").value(cv1Id.toString()))
                .andExpect(jsonPath("$.jdVersionId").value(jd2Id.toString()))
                .andExpect(jsonPath("$.taskLang").value("ja"))
                .andReturn();

        JsonNode cv3Json = objectMapper.readTree(res3.getResponse().getContentAsString());
        UUID cv3Id = UUID.fromString(cv3Json.get("cvId").asText());
        UUID cv3VersionId = UUID.fromString(cv3Json.get("versionId").asText());
        assertThat(cv3Id).isNotEqualTo(cv1Id).isNotEqualTo(cv2Id);
        assertThat(cv3VersionId).isNotEqualTo(cv1VersionId);

        // Xác minh tuyệt đối trong PostgreSQL: CV 1 gốc và cv_version 1 KHÔNG hề bị sửa đổi
        Map<String, Object> cv1RowAfter = jdbcTemplate.queryForMap(
                "SELECT id, name, current_version_id, updated_at FROM cv WHERE id = ?", cv1Id);
        Map<String, Object> cv1VersionAfter = jdbcTemplate.queryForMap(
                "SELECT id, cv_id, rev, parent_id, jd_version_id, template_id, task_lang, content::text AS content_text FROM cv_version WHERE id = ?",
                cv1VersionId);

        assertThat(cv1RowAfter).isEqualTo(cv1RowBefore);
        assertThat(cv1VersionAfter).isEqualTo(cv1VersionBefore);
    }

    @Test
    void tc038_japaneseOnlyTemplateWithViLanguage_returns422AndPersistsZeroRows() throws Exception {
        UUID profileVersionId = seedRichProfile(ownerId);
        int cvCountBefore = countOwnerCvs(ownerId);
        int versionCountBefore = countOwnerCvVersions(ownerId);

        Map<String, Object> invalidBody = new LinkedHashMap<>();
        invalidBody.put("name", "CV tiếng Việt trên mẫu Rirekisho chỉ Nhật");
        invalidBody.put("profileVersionId", profileVersionId.toString());
        invalidBody.put("templateId", TEMPLATE_RIREKISHO_JA_ID.toString());
        invalidBody.put("taskLang", "vi");

        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-tc038-vi-fail-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidBody)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("TEMPLATE_LANGUAGE_UNSUPPORTED"))
                .andExpect(jsonPath("$.fields", hasItem("templateId")))
                .andExpect(jsonPath("$.fields", hasItem("taskLang")));

        // Tuyệt đối không lưu CV sai ngôn ngữ vào PostgreSQL
        assertThat(countOwnerCvs(ownerId)).isEqualTo(cvCountBefore);
        assertThat(countOwnerCvVersions(ownerId)).isEqualTo(versionCountBefore);

        // Ngược lại, dùng đúng ngôn ngữ 'ja' cho Rirekisho phải thành công 201
        invalidBody.put("taskLang", "ja");
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-tc038-ja-ok-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidBody)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.taskLang").value("ja"));
    }

    @Test
    void deprecatedTemplate_returns409ProposingReplacementAndNeverAutoSwaps() throws Exception {
        UUID profileVersionId = seedRichProfile(ownerId);
        int cvCountBefore = countOwnerCvs(ownerId);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "CV dùng mẫu cũ đã ngừng phát hành");
        body.put("profileVersionId", profileVersionId.toString());
        body.put("templateId", TEMPLATE_DEPRECATED_ID.toString());
        body.put("taskLang", "vi");

        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-deprecated-tpl-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("TEMPLATE_DEPRECATED"))
                .andExpect(jsonPath("$.fields", hasItem("templateId")))
                .andExpect(jsonPath("$.fields", hasItem("replacementTemplateId:" + TEMPLATE_BILINGUAL_ID)))
                .andExpect(jsonPath("$.fields", hasItem("replacementTemplateCode:it-standard-bilingual-v1")));

        assertThat(countOwnerCvs(ownerId)).isEqualTo(cvCountBefore);
    }

    @Test
    void br007_onlyConfirmedEvidenceIncluded_projectsSeparatedFromWorkAndPendingCertsExcluded() throws Exception {
        UUID profileVersionId = seedRichProfile(ownerId);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "CV chuẩn bằng chứng đã xác nhận");
        body.put("profileVersionId", profileVersionId.toString());
        body.put("templateId", TEMPLATE_BILINGUAL_ID.toString());
        body.put("taskLang", "vi");

        MvcResult result = mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-br007-confirmed-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.jdVersionId").isEmpty())
                .andExpect(jsonPath("$.confirmedFactCount").value(3))
                .andExpect(jsonPath("$.excludedUnconfirmedCount").value(3))
                .andExpect(jsonPath("$.excludedPendingCertificationCount").value(1))
                .andExpect(jsonPath("$.content.projects", hasSize(1)))
                .andExpect(jsonPath("$.content.projects[0].projectCategory").value("ACADEMIC"))
                .andExpect(jsonPath("$.content.workExperiences", hasSize(0)))
                .andExpect(jsonPath("$.content.achievedCertifications", hasSize(1)))
                .andExpect(jsonPath("$.content.achievedCertifications[0].name").value("TOEIC"))
                .andExpect(jsonPath("$.content.confirmedFacts", hasSize(1)))
                .andExpect(jsonPath("$.content.confirmedFacts[0].factKey").value("skill.java"))
                .andReturn();

        // T010-L08: Parse JSON bằng ObjectMapper.readTree để xác minh cấu trúc & nội dung chính xác (không trim chuỗi thực tế)
        JsonNode apiResponseNode = objectMapper.readTree(result.getResponse().getContentAsString());
        JsonNode apiFactValueRaw = apiResponseNode.path("content").path("confirmedFacts").get(0).path("value");
        assertThat(apiFactValueRaw.isTextual()).isTrue();
        JsonNode apiFactValueJson = objectMapper.readTree(apiFactValueRaw.asText());
        assertThat(apiFactValueJson.isObject()).isTrue();
        assertThat(apiFactValueJson.size()).isEqualTo(1);
        assertThat(apiFactValueJson.has("text")).isTrue();
        assertThat(apiFactValueJson.get("text").isTextual()).isTrue();
        assertThat(apiFactValueJson.get("text").asText()).isEqualTo("Java 21, Spring Boot, PostgreSQL");

        // Đọc lại JSONB trực tiếp trong PostgreSQL Testcontainers để chắc chắn khớp cấu trúc {"text":"..."} và không chứa dữ liệu chưa xác nhận / chứng chỉ chờ kết quả
        UUID versionId = UUID.fromString(apiResponseNode.get("versionId").asText());
        String savedContentJson = jdbcTemplate.queryForObject(
                "SELECT content::text FROM cv_version WHERE id = ?", String.class, versionId);
        JsonNode savedContentNode = objectMapper.readTree(savedContentJson);
        assertThat(savedContentNode.get("confirmedFacts")).hasSize(1);
        JsonNode dbFactValueRaw = savedContentNode.get("confirmedFacts").get(0).get("value");
        assertThat(dbFactValueRaw.isTextual()).isTrue();
        JsonNode dbFactValueJson = objectMapper.readTree(dbFactValueRaw.asText());
        assertThat(dbFactValueJson.isObject()).isTrue();
        assertThat(dbFactValueJson.size()).isEqualTo(1);
        assertThat(dbFactValueJson.has("text")).isTrue();
        assertThat(dbFactValueJson.get("text").isTextual()).isTrue();
        assertThat(dbFactValueJson.get("text").asText()).isEqualTo("Java 21, Spring Boot, PostgreSQL");
        assertThat(savedContentNode.get("projects")).hasSize(1);
        assertThat(savedContentNode.get("workExperiences")).isEmpty();
        assertThat(savedContentNode.get("achievedCertifications")).hasSize(1);
        assertThat(savedContentJson)
                .contains("Hệ thống quản lý học tập")
                .contains("TOEIC")
                .contains("Java 21, Spring Boot, PostgreSQL")
                .doesNotContain("Dự án chưa xác nhận")
                .doesNotContain("AWAITING_RESULT")
                .doesNotContain("Rust (chưa xác nhận)")
                .doesNotContain("Kubernetes (chưa xác nhận)");
    }

    @Test
    void profileWithoutConfirmedFacts_returns422AndPersistsNothing() throws Exception {
        UUID unconfirmedProfileId = seedProfileWithoutConfirmedFacts(ownerId);
        int cvCountBefore = countOwnerCvs(ownerId);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", "CV từ hồ sơ chưa xác nhận");
        body.put("profileVersionId", unconfirmedProfileId.toString());
        body.put("templateId", TEMPLATE_BILINGUAL_ID.toString());
        body.put("taskLang", "vi");

        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-no-confirmed-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PROFILE_NO_CONFIRMED_FACTS"))
                .andExpect(jsonPath("$.fields", hasItem("profileVersionId")));

        assertThat(countOwnerCvs(ownerId)).isEqualTo(cvCountBefore);
    }

    @Test
    void nameValidation_andUnicode100CharsBoundary() throws Exception {
        UUID profileVersionId = seedRichProfile(ownerId);

        // 1. Tên rỗng toàn khoảng trắng -> 422
        Map<String, Object> blankBody = Map.of(
                "name", "     ",
                "profileVersionId", profileVersionId.toString(),
                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                "taskLang", "vi"
        );
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-name-blank-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(blankBody)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields", hasItem("name")));

        // 2. Tên 101 ký tự -> 422
        String name101 = "あ".repeat(101);
        Map<String, Object> tooLongBody = Map.of(
                "name", name101,
                "profileVersionId", profileVersionId.toString(),
                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                "taskLang", "ja"
        );
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-name-101-000002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(tooLongBody)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields", hasItem("name")));

        // 3. Tên đúng 100 ký tự Unicode Nhật-Việt -> 201 Created
        String name100 = "履歴書バックエンド".repeat(11) + "V"; // 9*11 + 1 = 100 code points
        assertThat(name100.codePointCount(0, name100.length())).isEqualTo(100);
        Map<String, Object> exact100Body = Map.of(
                "name", name100,
                "profileVersionId", profileVersionId.toString(),
                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                "taskLang", "ja"
        );
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-name-100-000003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(exact100Body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(name100));
    }

    @Test
    void securityAndBr004Ownership_enforces401_403_404_andRejectsOwnerIdField() throws Exception {
        UUID u1ProfileId = seedRichProfile(ownerId);
        UUID u2ProfileId = seedRichProfile(otherUserId);
        UUID u2JdId = seedApprovedJd(otherUserId, "U2 Secret JD", "MUST: Go");

        // Tạo 1 CV thuộc U2 để thử parentId chéo chủ
        accountProvider.authenticateAs(otherUserId);
        MvcResult u2CvRes = mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-u2-parent-00001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "U2 Private CV",
                                "profileVersionId", u2ProfileId.toString(),
                                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                                "taskLang", "vi"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        UUID u2CvVersionId = UUID.fromString(objectMapper.readTree(u2CvRes.getResponse().getContentAsString()).get("versionId").asText());

        // 1. Chưa đăng nhập -> 401
        accountProvider.clear();
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-unauth-key-00001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // 2. Tài khoản PENDING chưa xác minh -> 403
        accountProvider.authenticateAs(pendingUserId);
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-pending-key-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "CV tài khoản chưa xác minh",
                                "profileVersionId", u1ProfileId.toString(),
                                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                                "taskLang", "vi"
                        ))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_VERIFIED"));

        // 3. U1 dùng profileVersionId của U2 -> 404 (BR-004, không lộ tồn tại U2)
        accountProvider.authenticateAs(ownerId);
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-cross-profile-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Cross Profile",
                                "profileVersionId", u2ProfileId.toString(),
                                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                                "taskLang", "vi"
                        ))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROFILE_VERSION_NOT_FOUND"));

        // 4. U1 dùng jdVersionId của U2 -> 404
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-cross-jd-0000002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Cross JD",
                                "profileVersionId", u1ProfileId.toString(),
                                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                                "taskLang", "vi",
                                "jdVersionId", u2JdId.toString()
                        ))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("JD_VERSION_NOT_FOUND"));

        // 5. U1 dùng parentId của U2 -> 404
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-cross-parent-003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Cross Parent",
                                "profileVersionId", u1ProfileId.toString(),
                                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                                "taskLang", "vi",
                                "parentId", u2CvVersionId.toString()
                        ))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CV_VERSION_NOT_FOUND"));

        // 6. Gửi trường thừa ownerId trái additionalProperties: false -> 422
        Map<String, Object> extraFieldBody = new LinkedHashMap<>();
        extraFieldBody.put("name", "Extra OwnerId Field");
        extraFieldBody.put("profileVersionId", u1ProfileId.toString());
        extraFieldBody.put("templateId", TEMPLATE_BILINGUAL_ID.toString());
        extraFieldBody.put("taskLang", "vi");
        extraFieldBody.put("ownerId", otherUserId.toString());
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-extra-field-0004")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(extraFieldBody)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields", hasItem("ownerId")));
    }

    @Test
    void idempotencyReplayAndConflict_andMissingKey400() throws Exception {
        UUID profileVersionId = seedRichProfile(ownerId);

        // Thiếu Idempotency-Key -> 400
        mockMvc.perform(post("/api/v1/cvs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Missing Key",
                                "profileVersionId", profileVersionId.toString(),
                                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                                "taskLang", "vi"
                        ))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));

        String key = "t010-idem-replay-key-0001";
        String payload = objectMapper.writeValueAsString(Map.of(
                "name", "CV Idempotent",
                "profileVersionId", profileVersionId.toString(),
                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                "taskLang", "vi"
        ));

        MvcResult first = mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode firstJson = objectMapper.readTree(first.getResponse().getContentAsString());

        // Gửi lại cùng khóa và cùng nội dung -> trả y nguyên cvId & versionId, không nhân bản bản ghi DB
        MvcResult replay = mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode replayJson = objectMapper.readTree(replay.getResponse().getContentAsString());

        assertThat(replayJson.get("cvId").asText()).isEqualTo(firstJson.get("cvId").asText());
        assertThat(replayJson.get("versionId").asText()).isEqualTo(firstJson.get("versionId").asText());
        assertThat(countOwnerCvs(ownerId)).isEqualTo(1);

        // Dùng lại cùng khóa nhưng đổi tên CV -> 409 IDEMPOTENCY_CONFLICT
        String conflictPayload = objectMapper.writeValueAsString(Map.of(
                "name", "CV Khác Nội Dung",
                "profileVersionId", profileVersionId.toString(),
                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                "taskLang", "vi"
        ));
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", key)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(conflictPayload))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
    }

    @Test
    void aux009ListCvs_andAux026Catalog_filterIsolateAndValidate() throws Exception {
        UUID u1ProfileId = seedRichProfile(ownerId);
        UUID u2ProfileId = seedRichProfile(otherUserId);

        // U1 tạo 2 CV
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-list-u1-cv1-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "CV Backend Tokyo",
                                "profileVersionId", u1ProfileId.toString(),
                                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                                "taskLang", "vi"
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-list-u1-cv2-0002")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "履歴書 Osaka Java",
                                "profileVersionId", u1ProfileId.toString(),
                                "templateId", TEMPLATE_RIREKISHO_JA_ID.toString(),
                                "taskLang", "ja"
                        ))))
                .andExpect(status().isCreated());

        // U2 tạo 1 CV (không được lộ sang U1)
        accountProvider.authenticateAs(otherUserId);
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-list-u2-cv1-0003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "CV Backend Tokyo Secret U2",
                                "profileVersionId", u2ProfileId.toString(),
                                "templateId", TEMPLATE_BILINGUAL_ID.toString(),
                                "taskLang", "vi"
                        ))))
                .andExpect(status().isCreated());

        // U1 liệt kê toàn bộ & tìm theo query
        accountProvider.authenticateAs(ownerId);
        mockMvc.perform(get("/api/v1/cvs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[*].name", not(hasItem(containsString("Secret U2")))));

        mockMvc.perform(get("/api/v1/cvs").param("query", "tokyo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].name").value("CV Backend Tokyo"));

        // Cursor hỏng -> 400 INVALID_CURSOR
        mockMvc.perform(get("/api/v1/cvs").param("cursor", "!!!not-base64!!!"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CURSOR"));

        // AUX-026 Catalog VI & JA chỉ trả 3 mẫu PUBLISHED (không trả mẫu DEPRECATED)
        mockMvc.perform(get("/api/v1/catalog")
                        .param("kind", "CV_TEMPLATE")
                        .param("locale", "vi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("CV_TEMPLATE"))
                .andExpect(jsonPath("$.locale").value("vi"))
                .andExpect(jsonPath("$.items", hasSize(3)))
                .andExpect(jsonPath("$.items[*].code", not(hasItem("it-legacy-v0"))));

        mockMvc.perform(get("/api/v1/catalog")
                        .param("kind", "CV_TEMPLATE")
                        .param("locale", "ja"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locale").value("ja"))
                .andExpect(jsonPath("$.items", hasSize(3)));

        // Locale không hợp lệ -> 422
        mockMvc.perform(get("/api/v1/catalog")
                        .param("kind", "CV_TEMPLATE")
                        .param("locale", "en"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void openApiBusinessGroupExportsT010Endpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs/02-business-api-v1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/cvs'].post.operationId").value("api_019"))
                .andExpect(jsonPath("$.paths['/api/v1/cvs'].get.operationId").value("aux_009"))
                .andExpect(jsonPath("$.paths['/api/v1/catalog'].get.operationId").value("aux_026"));
    }

    private UUID createAccount(String email, AccountStatus status, Instant verifiedAt) {
        Instant now = Instant.now();
        Account account = new Account(
                UUID.randomUUID(),
                email,
                "$2a$10$abcdefghijklmnopqrstuv12345678901234567890123456789012",
                status,
                verifiedAt,
                now
        );
        accountRepository.saveAndFlush(account);
        return account.getId();
    }

    private UUID seedRichProfile(UUID userId) {
        Instant now = Instant.now();
        ProfileVersion version = new ProfileVersion(UUID.randomUUID(), userId, 1, null, null, true, "{}", now);
        profileVersionRepository.saveAndFlush(version);

        // 1 dự án học tập ĐÃ XÁC NHẬN
        profileProjectRepository.saveAndFlush(new ProfileProject(
                UUID.randomUUID(),
                userId,
                version.getId(),
                "proj-lms",
                "Hệ thống quản lý học tập",
                ProjectCategory.ACADEMIC,
                4,
                "Backend Developer",
                "Thiết kế API Java Spring Boot và PostgreSQL cho 12 endpoint CRUD",
                "Đạt 90% độ phủ kiểm thử tự động",
                "https://github.com/demo-student/lms-backend",
                true,
                now
        ));

        // 1 dự án CHƯA XÁC NHẬN (bị loại)
        profileProjectRepository.saveAndFlush(new ProfileProject(
                UUID.randomUUID(),
                userId,
                version.getId(),
                "proj-draft",
                "Dự án chưa xác nhận",
                ProjectCategory.PERSONAL,
                1,
                "Developer",
                "Chưa rà soát",
                null,
                null,
                false,
                now
        ));

        // 1 SKILL đã xác nhận (chuẩn cấu trúc JSONB {"text":"..."} như ProfileService.parseGeneralFact)
        profileFactRepository.saveAndFlush(new ProfileFact(
                UUID.randomUUID(),
                userId,
                version.getId(),
                "SKILL",
                "skill.java",
                "{\"text\":\"Java 21, Spring Boot, PostgreSQL\"}",
                FactSourceType.SELF_DECLARED,
                null,
                "manual",
                true,
                now
        ));

        // 1 SKILL chưa xác nhận (bị loại)
        profileFactRepository.saveAndFlush(new ProfileFact(
                UUID.randomUUID(),
                userId,
                version.getId(),
                "SKILL",
                "skill.rust",
                "{\"text\":\"Rust (chưa xác nhận)\"}",
                FactSourceType.IMPORTED_DOCUMENT,
                null,
                "cv:p1",
                false,
                now
        ));

        // 1 TECHNOLOGY (bị loại theo BR-031 vì không tự suy thành kỹ năng cá nhân)
        profileFactRepository.saveAndFlush(new ProfileFact(
                UUID.randomUUID(),
                userId,
                version.getId(),
                "TECHNOLOGY",
                "tech.k8s",
                "{\"text\":\"Kubernetes (chưa xác nhận)\"}",
                FactSourceType.GITHUB,
                null,
                "github:repo",
                true,
                now
        ));

        // 1 chứng chỉ ACHIEVED đã xác nhận (được đưa vào CV)
        profileFactRepository.saveAndFlush(new ProfileFact(
                UUID.randomUUID(),
                userId,
                version.getId(),
                "CERTIFICATION",
                "cert.toeic",
                "{\"name\":\"TOEIC\",\"level\":\"780\",\"status\":\"ACHIEVED\",\"issuer\":\"ETS\",\"date\":\"2025-05\"}",
                FactSourceType.SELF_DECLARED,
                null,
                "manual",
                true,
                now
        ));

        // 1 chứng chỉ AWAITING_RESULT đã xác nhận trạng thái chờ (KHÔNG được đưa vào achievedCertifications theo TC-024)
        profileFactRepository.saveAndFlush(new ProfileFact(
                UUID.randomUUID(),
                userId,
                version.getId(),
                "CERTIFICATION",
                "cert.jlpt.n3",
                "{\"name\":\"JLPT\",\"level\":\"N3\",\"status\":\"AWAITING_RESULT\",\"issuer\":\"JEES\",\"date\":\"2025-12\"}",
                FactSourceType.SELF_DECLARED,
                null,
                "manual",
                true,
                now
        ));

        return version.getId();
    }

    private UUID seedProfileWithoutConfirmedFacts(UUID userId) {
        Instant now = Instant.now();
        ProfileVersion version = new ProfileVersion(UUID.randomUUID(), userId, 1, null, null, true, "{}", now);
        profileVersionRepository.saveAndFlush(version);
        profileFactRepository.saveAndFlush(new ProfileFact(
                UUID.randomUUID(),
                userId,
                version.getId(),
                "SKILL",
                "skill.unconfirmed",
                "{\"text\":\"Java chưa xác nhận\"}",
                FactSourceType.SELF_DECLARED,
                null,
                "manual",
                false,
                now
        ));
        return version.getId();
    }

    private UUID seedApprovedJd(UUID userId, String title, String reqCriterion) {
        Instant now = Instant.now();
        UUID rootId = UUID.randomUUID();
        JdVersion jdVersion = new JdVersion(
                UUID.randomUUID(),
                userId,
                rootId,
                null,
                2,
                title + "\n" + reqCriterion + "\nVị trí mẫu dùng cho kiểm thử T010 với độ dài trên 50 ký tự hợp lệ.",
                "https://careers.example.invalid/jobs/" + rootId,
                "ja",
                "vi",
                now,
                now
        );
        jdVersionRepository.saveAndFlush(jdVersion);
        jdRequirementRepository.saveAndFlush(new JdRequirement(
                UUID.randomUUID(),
                userId,
                jdVersion.getId(),
                1,
                JdRequirementCategory.MUST,
                reqCriterion,
                reqCriterion,
                0,
                reqCriterion.length(),
                null,
                false,
                now
        ));
        return jdVersion.getId();
    }

    private int countOwnerCvs(UUID userId) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM cv WHERE user_id = ?", Integer.class, userId);
        return count != null ? count : 0;
    }

    private int countOwnerCvVersions(UUID userId) {
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM cv_version WHERE user_id = ?", Integer.class, userId);
        return count != null ? count : 0;
    }
}
