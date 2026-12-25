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
import com.ijca.modules.career.api.ActiveCareerTargetView;
import com.ijca.modules.career.api.CareerSeedCommand;
import com.ijca.modules.career.api.CareerSeedPort;
import com.ijca.modules.career.api.CareerTargetPersonalizationGate;
import com.ijca.modules.career.api.CareerTargetResult;
import com.ijca.modules.career.api.CareerTargetUseCase;
import com.ijca.modules.career.api.UpdateCareerTargetRequest;
import com.ijca.modules.career.application.CareerTargetService;
import com.ijca.modules.career.domain.CareerLevel;
import com.ijca.modules.career.domain.CareerRoleCatalog;
import com.ijca.modules.career.domain.CareerTarget;
import com.ijca.modules.career.domain.JapaneseLevel;
import com.ijca.modules.career.domain.ProfileVersion;
import com.ijca.modules.career.infrastructure.CareerTargetRepository;
import com.ijca.modules.career.infrastructure.ProfileVersionRepository;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdentityAccountQuery;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.IdempotencyRecordRepository;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.CurrentAccountProvider;
import com.ijca.support.PostgresContainerSupport;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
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
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Kiểm thử tích hợp đầy đủ cho T005A (FR-PRO-001, UC-005, API-011, BR-004, BR-005, BR-030,
 * phần Backend của TC-021 & TC-022) trên PostgreSQL 16 thật (Testcontainers + Flyway V1 & V2).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.api.career-target.enabled=true",
        "springdoc.api-docs.enabled=true"
})
class CareerTargetApiIntegrationTest extends PostgresContainerSupport {

    @TestConfiguration
    static class StubAuthConfig {
        @Bean
        @Primary
        MutableTestAccountProvider testCareerAccountProvider() {
            return new MutableTestAccountProvider();
        }
    }

    static class MutableTestAccountProvider implements CurrentAccountProvider {
        private final AtomicReference<UUID> currentId = new AtomicReference<>();

        void authenticateAs(UUID accountId) {
            currentId.set(accountId);
        }

        void clear() {
            currentId.set(null);
        }

        @Override
        public Optional<UUID> getCurrentAccountId() {
            return Optional.ofNullable(currentId.get());
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MutableTestAccountProvider authProvider;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private CareerTargetRepository careerTargetRepository;

    @Autowired
    private ProfileVersionRepository profileVersionRepository;

    @MockitoSpyBean
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Autowired
    private CareerTargetUseCase careerTargetUseCase;

    @Autowired
    private CareerTargetPersonalizationGate personalizationGate;

    @Autowired
    private IdentityAccountQuery identityAccountQuery;

    @Autowired
    private IdempotencyPort idempotencyPort;

    @Autowired
    private CareerSeedPort careerSeedPort;

    private UUID accountAId;
    private UUID accountBId;
    private UUID pendingAccountId;

    @BeforeEach
    void setUpAccounts() {
        authProvider.clear();
        reset(idempotencyRecordRepository);

        accountAId = UUID.randomUUID();
        accountBId = UUID.randomUUID();
        pendingAccountId = UUID.randomUUID();
        Instant now = Instant.now();

        accountRepository.saveAndFlush(new Account(
                accountAId,
                "target-a-" + accountAId + "@example.com",
                "{disabled}test-only-hash-a",
                AccountStatus.ACTIVE,
                now,
                now
        ));
        accountRepository.saveAndFlush(new Account(
                accountBId,
                "target-b-" + accountBId + "@example.com",
                "{disabled}test-only-hash-b",
                AccountStatus.ACTIVE,
                now,
                now
        ));
        accountRepository.saveAndFlush(new Account(
                pendingAccountId,
                "target-pending-" + pendingAccountId + "@example.com",
                "{disabled}test-only-hash-pending",
                AccountStatus.PENDING,
                null,
                now
        ));
    }

    @AfterEach
    void tearDown() {
        authProvider.clear();
        reset(idempotencyRecordRepository);
    }

    @Test
    void shouldCreateFirstTargetUpdateWithHistoryPreservationAndKeepProfileVersionLink() throws Exception {
        authProvider.authenticateAs(accountAId);

        // 1. Tạo mục tiêu lần đầu (TC-021 Backend: Backend Intern, N4) với If-None-Match: *
        MvcResult createResult = mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-create-v1-0001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "BACKEND",
                                  "level": "INTERN",
                                  "japaneseLevel": "N4",
                                  "goal": "  Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.  "
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.targetId").isNotEmpty())
                .andExpect(jsonPath("$.revision").value(1))
                .andReturn();

        JsonNode createdJson = objectMapper.readTree(createResult.getResponse().getContentAsString());
        UUID targetV1Id = UUID.fromString(createdJson.get("targetId").asText());

        // Gắn một profile_version tham chiếu target_v1 để kiểm chứng bảo toàn liên kết lịch sử
        ProfileVersion historicalProfile = profileVersionRepository.saveAndFlush(new ProfileVersion(
                UUID.randomUUID(),
                accountAId,
                1,
                targetV1Id,
                null,
                true,
                "{\"schemaVersion\":1}",
                Instant.now()
        ));

        // 2. Cập nhật sang mục tiêu mới (tiếng Nhật) với If-Match: "v1"
        MvcResult updateResult = mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-update-v2-0001")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "BRSE",
                                  "level": "JUNIOR",
                                  "japaneseLevel": "N2",
                                  "goal": "日本の自社開発企業でブリッジSEとして開発チームと顧客の架け橋になる。"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v2\""))
                .andExpect(jsonPath("$.targetId").isNotEmpty())
                .andExpect(jsonPath("$.revision").value(2))
                .andReturn();

        JsonNode updatedJson = objectMapper.readTree(updateResult.getResponse().getContentAsString());
        UUID targetV2Id = UUID.fromString(updatedJson.get("targetId").asText());
        assertThat(targetV2Id).isNotEqualTo(targetV1Id);

        // 3. Xác minh lịch sử: giữ nguyên bản cũ (inactive), chỉ có đúng 1 bản active (v2), liên kết cũ nguyên vẹn
        List<CareerTarget> history = careerTargetRepository.findAllByUserIdOrderByRevDesc(accountAId);
        assertThat(history).hasSize(2);
        assertThat(history.stream().filter(CareerTarget::isActive).count()).isEqualTo(1);

        CareerTarget v2 = history.get(0);
        CareerTarget v1 = history.get(1);

        assertThat(v2.getId()).isEqualTo(targetV2Id);
        assertThat(v2.getRev()).isEqualTo(2);
        assertThat(v2.isActive()).isTrue();
        assertThat(v2.getRoleCode()).isEqualTo("BRSE");
        assertThat(v2.getLevel()).isEqualTo(CareerLevel.JUNIOR);
        assertThat(v2.getJapaneseLevel()).isEqualTo(JapaneseLevel.N2);
        assertThat(v2.getGoal()).isEqualTo("日本の自社開発企業でブリッジSEとして開発チームと顧客の架け橋になる。");

        assertThat(v1.getId()).isEqualTo(targetV1Id);
        assertThat(v1.getRev()).isEqualTo(1);
        assertThat(v1.isActive()).isFalse();
        assertThat(v1.getRoleCode()).isEqualTo("BACKEND");
        assertThat(v1.getLevel()).isEqualTo(CareerLevel.INTERN);
        assertThat(v1.getJapaneseLevel()).isEqualTo(JapaneseLevel.N4);
        assertThat(v1.getGoal()).isEqualTo("Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.");

        ProfileVersion reloadedProfile = profileVersionRepository.findById(historicalProfile.getId()).orElseThrow();
        assertThat(reloadedProfile.getTargetId()).isEqualTo(targetV1Id);
    }

    @Test
    void shouldValidateMissingSingleAndMultipleFieldsNullBlankAndWrongFieldNamesWith422() throws Exception {
        authProvider.authenticateAs(accountAId);

        // Thiếu roleCode (TC-022 input)
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-val-missing-role-01")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "   ",
                                  "level": "INTERN",
                                  "japaneseLevel": "N4",
                                  "goal": "Chuẩn bị phỏng vấn Backend Intern."
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.messageKey").value("career.target.validation.failed"))
                .andExpect(jsonPath("$.fields.length()").value(1))
                .andExpect(jsonPath("$.fields[0]").value("roleCode"));

        // Thiếu level
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-val-missing-level-01")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "BACKEND",
                                  "level": null,
                                  "japaneseLevel": "N4",
                                  "goal": "Chuẩn bị phỏng vấn Backend Intern."
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("level"));

        // Thiếu japaneseLevel
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-val-missing-jp-001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "BACKEND",
                                  "level": "INTERN",
                                  "japaneseLevel": "",
                                  "goal": "Chuẩn bị phỏng vấn Backend Intern."
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("japaneseLevel"));

        // Thiếu goal (chỉ khoảng trắng)
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-val-missing-goal-01")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "BACKEND",
                                  "level": "INTERN",
                                  "japaneseLevel": "N4",
                                  "goal": "      "
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("goal"));

        // Thiếu nhiều trường cùng lúc (cả 4 trường null/rỗng)
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-val-missing-all-01")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields.length()").value(4))
                .andExpect(jsonPath("$.fields[0]").value("roleCode"))
                .andExpect(jsonPath("$.fields[1]").value("level"))
                .andExpect(jsonPath("$.fields[2]").value("japaneseLevel"))
                .andExpect(jsonPath("$.fields[3]").value("goal"));

        // Dùng sai tên trường (role / jlpt thay vì roleCode / japaneseLevel) -> từ chối 422
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-val-wrong-keys-001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "role": "BACKEND",
                                  "level": "INTERN",
                                  "jlpt": "N4",
                                  "goal": "Chuẩn bị phỏng vấn Backend Intern."
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("roleCode"))
                .andExpect(jsonPath("$.fields[1]").value("japaneseLevel"));

        // Không ghi dữ liệu lỗi nào xuống database
        assertThat(careerTargetRepository.findAllByUserIdOrderByRevDesc(accountAId)).isEmpty();
    }

    @Test
    void shouldRejectUnknownOrInactiveRoleCodeAndInvalidEnums() throws Exception {
        authProvider.authenticateAs(accountAId);

        // roleCode không tồn tại trong danh mục SRS
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-unknown-role-0001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "UNKNOWN_ROLE",
                                  "level": "INTERN",
                                  "japaneseLevel": "N4",
                                  "goal": "Chuẩn bị phỏng vấn Backend Intern."
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("roleCode"));

        // level không hợp lệ
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-invalid-level-001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "BACKEND",
                                  "level": "PRINCIPAL",
                                  "japaneseLevel": "N4",
                                  "goal": "Chuẩn bị phỏng vấn Backend Intern."
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("level"));

        // japaneseLevel không hợp lệ
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-invalid-jp-00001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "BACKEND",
                                  "level": "INTERN",
                                  "japaneseLevel": "N6",
                                  "goal": "Chuẩn bị phỏng vấn Backend Intern."
                                }
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("japaneseLevel"));

        // roleCode tồn tại trong danh mục nhưng đã bị tắt (active = false) -> từ chối 422
        CareerRoleCatalog catalogWithInactive = CareerRoleCatalog.of(List.of(
                new CareerRoleCatalog.RoleEntry("BACKEND", "Backend Developer", true),
                new CareerRoleCatalog.RoleEntry("LEGACY_FLASH", "Legacy Flash Developer", false)
        ));
        CareerTargetService serviceWithInactiveRole = new CareerTargetService(
                identityAccountQuery,
                idempotencyPort,
                careerTargetRepository,
                objectMapper,
                catalogWithInactive
        );

        assertThatThrownBy(() -> serviceWithInactiveRole.upsertCareerTarget(
                accountAId,
                new UpdateCareerTargetRequest("LEGACY_FLASH", "INTERN", "N4", "Mục tiêu hợp lệ 5 ký tự trở lên."),
                "target-inactive-role-001",
                null,
                "*"
        ))
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(apiEx.getCode()).isEqualTo("VALIDATION_FAILED");
                    assertThat(apiEx.getFields()).containsExactly("roleCode");
                });

        assertThat(careerTargetRepository.findAllByUserIdOrderByRevDesc(accountAId)).isEmpty();
    }

    @Test
    void shouldEnforceGoalLengthBoundaries4_5_500_501Characters() throws Exception {
        authProvider.authenticateAs(accountAId);

        String len4 = "abcd";
        String len5 = "日本語目標"; // đúng 5 ký tự UTF-8 tiếng Nhật
        String len500 = "あ".repeat(500);
        String len501 = "あ".repeat(501);

        // 4 ký tự (và khoảng trắng đầu cuối sau khi cắt vẫn chỉ 4 ký tự) -> 422
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-goal-len-4-000001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateCareerTargetRequest("BACKEND", "INTERN", "N4", "  " + len4 + "  "))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("goal"));

        // 501 ký tự -> 422
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-goal-len-501-0001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateCareerTargetRequest("BACKEND", "INTERN", "N4", len501))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("goal"));

        // Đúng 5 ký tự -> 200 (v1)
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-goal-len-5-000001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateCareerTargetRequest("BACKEND", "INTERN", "NONE", "  " + len5 + "  "))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.revision").value(1));

        // Đúng 500 ký tự -> 200 (v2)
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-goal-len-500-0001")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new UpdateCareerTargetRequest("BACKEND", "FRESHER", "N5", len500))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v2\""))
                .andExpect(jsonPath("$.revision").value(2));

        CareerTarget active = careerTargetRepository.findByUserIdAndActiveTrue(accountAId).orElseThrow();
        assertThat(active.getGoal()).hasSize(500);
    }

    @Test
    void shouldRejectUnauthenticated401AndUnverifiedPending403() throws Exception {
        String validBody = """
                {
                  "roleCode": "BACKEND",
                  "level": "INTERN",
                  "japaneseLevel": "N4",
                  "goal": "Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật."
                }
                """;

        // Chưa xác thực -> 401
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-unauth-key-000001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));

        // Tài khoản PENDING chưa xác minh email -> 403
        authProvider.authenticateAs(pendingAccountId);
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-pending-key-00001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validBody))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ACCOUNT_FORBIDDEN"));
    }

    @Test
    void shouldIsolateTargetsAndIdempotencyKeysBetweenTwoAccounts() throws Exception {
        String sharedKey = "shared-target-idem-key-0001";

        // Tài khoản A tạo BACKEND/INTERN/N4
        authProvider.authenticateAs(accountAId);
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", sharedKey)
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "BACKEND",
                                  "level": "INTERN",
                                  "japaneseLevel": "N4",
                                  "goal": "Mục tiêu riêng của tài khoản A."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""));

        // Tài khoản B dùng CÙNG Idempotency-Key nhưng payload khác -> không xung đột với A
        authProvider.authenticateAs(accountBId);
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", sharedKey)
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "FRONTEND",
                                  "level": "FRESHER",
                                  "japaneseLevel": "N3",
                                  "goal": "Mục tiêu riêng của tài khoản B."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""));

        // Tài khoản A cập nhật lên v2 -> KHÔNG ảnh hưởng đến tài khoản B
        authProvider.authenticateAs(accountAId);
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "account-a-update-v2-0001")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "FULLSTACK",
                                  "level": "JUNIOR",
                                  "japaneseLevel": "N2",
                                  "goal": "Cập nhật mục tiêu mới cho tài khoản A."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v2\""));

        CareerTarget activeA = careerTargetRepository.findByUserIdAndActiveTrue(accountAId).orElseThrow();
        CareerTarget activeB = careerTargetRepository.findByUserIdAndActiveTrue(accountBId).orElseThrow();

        assertThat(activeA.getRoleCode()).isEqualTo("FULLSTACK");
        assertThat(activeA.getRev()).isEqualTo(2);
        assertThat(activeB.getRoleCode()).isEqualTo("FRONTEND");
        assertThat(activeB.getRev()).isEqualTo(1);
        assertThat(activeB.getGoal()).isEqualTo("Mục tiêu riêng của tài khoản B.");
    }

    @Test
    void shouldEnforceIdempotencyValidationReplayConflict409AndVersionPreconditions412() throws Exception {
        authProvider.authenticateAs(accountAId);

        String payloadV1 = """
                {
                  "roleCode": "BACKEND",
                  "level": "INTERN",
                  "japaneseLevel": "N4",
                  "goal": "Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật."
                }
                """;

        // Idempotency-Key quá ngắn (15 ký tự) -> 400
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "short-key-12345")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadV1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));

        // Thiếu cả If-Match và If-None-Match -> 412
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-no-precond-000001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadV1))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("PRECONDITION_REQUIRED"));

        // Gửi đồng thời cả If-Match và If-None-Match -> 400
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-both-precond-0001")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadV1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PRECONDITION_HEADERS"));

        // Tạo lần đầu thành công
        MvcResult firstCall = mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-replay-key-000001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadV1))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andReturn();
        String targetV1Id = objectMapper.readTree(firstCall.getResponse().getContentAsString())
                .get("targetId").asText();

        // Phát lại cùng khóa + cùng payload -> trả 200 cùng targetId & revision=1, KHÔNG tạo revision mới
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-replay-key-000001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadV1))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.targetId").value(targetV1Id))
                .andExpect(jsonPath("$.revision").value(1));

        assertThat(careerTargetRepository.findAllByUserIdOrderByRevDesc(accountAId)).hasSize(1);

        // Tái sử dụng cùng khóa + payload khác -> 409 IDEMPOTENCY_CONFLICT
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-replay-key-000001")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "FRONTEND",
                                  "level": "INTERN",
                                  "japaneseLevel": "N4",
                                  "goal": "Nội dung khác hoàn toàn với khóa chống trùng cũ."
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));

        // Dùng If-None-Match: * khi đã tồn tại -> 412
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-create-again-0001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadV1))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));

        // Cập nhật hợp lệ v1 -> v2
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-valid-v2-00000001")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "DEVOPS",
                                  "level": "MIDDLE",
                                  "japaneseLevel": "N3",
                                  "goal": "Xây dựng hạ tầng CI/CD ổn định cho doanh nghiệp Nhật."
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v2\""));

        // Gửi lại ETag cũ "v1" khi bản hiện tại đã là "v2" -> 412 VERSION_CONFLICT
        mockMvc.perform(put("/api/v1/me/target")
                        .header("Idempotency-Key", "target-stale-etag-000001")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "CLOUD",
                                  "level": "SENIOR",
                                  "japaneseLevel": "N1",
                                  "goal": "Gửi đè với phiên bản ETag cũ để kiểm tra 412."
                                }
                                """))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));

        CareerTarget currentActive = careerTargetRepository.findByUserIdAndActiveTrue(accountAId).orElseThrow();
        assertThat(currentActive.getRev()).isEqualTo(2);
        assertThat(currentActive.getRoleCode()).isEqualTo("DEVOPS");
    }

    @Test
    void shouldHandleConcurrentUpdatesSafelyWithOneSuccessAndOne412Conflict() throws Exception {
        careerTargetUseCase.upsertCareerTarget(
                accountAId,
                new UpdateCareerTargetRequest("BACKEND", "INTERN", "N4", "Mục tiêu khởi tạo trước khi đua luồng."),
                "target-conc-init-0000001",
                null,
                "*"
        );

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Object> task1 = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                return careerTargetUseCase.upsertCareerTarget(
                        accountAId,
                        new UpdateCareerTargetRequest("BACKEND", "FRESHER", "N3", "Luồng cập nhật đồng thời số 1."),
                        "target-conc-tx1-00000001",
                        "\"v1\"",
                        null
                );
            } catch (ApiException ex) {
                return ex;
            }
        };

        Callable<Object> task2 = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                return careerTargetUseCase.upsertCareerTarget(
                        accountAId,
                        new UpdateCareerTargetRequest("DATA_ENGINEER", "JUNIOR", "N2", "Luồng cập nhật đồng thời số 2."),
                        "target-conc-tx2-00000001",
                        "\"v1\"",
                        null
                );
            } catch (ApiException ex) {
                return ex;
            }
        };

        try {
            Future<Object> f1 = pool.submit(task1);
            Future<Object> f2 = pool.submit(task2);
            assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
            start.countDown();

            List<Object> outcomes = new ArrayList<>();
            outcomes.add(f1.get(15, TimeUnit.SECONDS));
            outcomes.add(f2.get(15, TimeUnit.SECONDS));

            long successes = outcomes.stream().filter(CareerTargetResult.class::isInstance).count();
            long conflicts = outcomes.stream()
                    .filter(ApiException.class::isInstance)
                    .map(ApiException.class::cast)
                    .filter(ex -> ex.getStatus() == HttpStatus.PRECONDITION_FAILED)
                    .count();

            assertThat(successes).isEqualTo(1);
            assertThat(conflicts).isEqualTo(1);

            List<CareerTarget> history = careerTargetRepository.findAllByUserIdOrderByRevDesc(accountAId);
            assertThat(history).hasSize(2);
            assertThat(history.stream().filter(CareerTarget::isActive).count()).isEqualTo(1);
            assertThat(history.get(0).getRev()).isEqualTo(2);
            assertThat(history.get(1).getRev()).isEqualTo(1);
            assertThat(history.get(1).isActive()).isFalse();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void shouldRollbackOldActiveTargetWhenTransactionFails() {
        CareerTargetResult created = careerTargetUseCase.upsertCareerTarget(
                accountAId,
                new UpdateCareerTargetRequest("BACKEND", "INTERN", "N4", "Mục tiêu ổn định trước khi lỗi transaction."),
                "target-rb-init-000000001",
                null,
                "*"
        );
        UUID v1Id = created.body().targetId();

        // Giả lập lỗi ghi bản ghi idempotency ngay sau khi đã hạ cờ v1 và chèn v2
        doThrow(new DataRetrievalFailureException("Simulated failure during idempotency persistence"))
                .when(idempotencyRecordRepository).saveAndFlush(any());

        assertThatThrownBy(() -> careerTargetUseCase.upsertCareerTarget(
                accountAId,
                new UpdateCareerTargetRequest("AI_ML", "JUNIOR", "N2", "Mục tiêu mới phải bị rollback hoàn toàn."),
                "target-rb-fail-000000001",
                "\"v1\"",
                null
        )).isInstanceOf(DataRetrievalFailureException.class);

        // Xác minh rollback nguyên tử: v1 VẪN active = true và KHÔNG tồn tại bản ghi v2 nào
        List<CareerTarget> history = careerTargetRepository.findAllByUserIdOrderByRevDesc(accountAId);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getId()).isEqualTo(v1Id);
        assertThat(history.get(0).getRev()).isEqualTo(1);
        assertThat(history.get(0).isActive()).isTrue();
        assertThat(history.get(0).getRoleCode()).isEqualTo("BACKEND");
    }

    @Test
    void shouldEnforceBr005PersonalizationGateForTc021AndTc022WithoutInvokingAi() {
        AtomicBoolean fakeAiInvoked = new AtomicBoolean(false);

        // TC-022 (Backend gate): Chưa có mục tiêu -> 422, chỉ rõ 4 trường thiếu, KHÔNG gọi AI
        assertThatThrownBy(() -> {
            personalizationGate.requireCompleteTargetForPersonalization(accountAId);
            fakeAiInvoked.set(true);
        })
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(apiEx.getCode()).isEqualTo("CAREER_TARGET_INCOMPLETE");
                    assertThat(apiEx.getFields()).containsExactly("roleCode", "level", "japaneseLevel", "goal");
                });
        assertThat(fakeAiInvoked).isFalse();

        // TC-022 (Hồ sơ thiếu đúng vị trí roleCode): 422, hỏi vị trí, KHÔNG gọi AI
        assertThatThrownBy(() -> {
            personalizationGate.requireCompleteTargetFields(
                    null,
                    "INTERN",
                    "N4",
                    "Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật."
            );
            fakeAiInvoked.set(true);
        })
                .isInstanceOf(ApiException.class)
                .satisfies(ex -> {
                    ApiException apiEx = (ApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
                    assertThat(apiEx.getCode()).isEqualTo("CAREER_TARGET_INCOMPLETE");
                    assertThat(apiEx.getMessageKey()).isEqualTo("career.target.role_code.required_for_personalization");
                    assertThat(apiEx.getFields()).containsExactly("roleCode");
                });
        assertThat(fakeAiInvoked).isFalse();

        // TC-021 (Backend gate): Sau khi lưu đủ 4 trường (Backend Intern, N4) -> qua cổng BR-005 sẵn sàng bước chọn dữ liệu AI
        CareerTargetResult saved = careerTargetUseCase.upsertCareerTarget(
                accountAId,
                new UpdateCareerTargetRequest("BACKEND", "INTERN", "N4", "Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật."),
                "target-tc021-gate-000001",
                null,
                "*"
        );

        ActiveCareerTargetView gateView = personalizationGate.requireCompleteTargetForPersonalization(accountAId);
        assertThat(gateView.targetId()).isEqualTo(saved.body().targetId());
        assertThat(gateView.revision()).isEqualTo(1);
        assertThat(gateView.roleCode()).isEqualTo("BACKEND");
        assertThat(gateView.level()).isEqualTo("INTERN");
        assertThat(gateView.japaneseLevel()).isEqualTo("N4");
    }

    @Test
    void shouldExposeApi011InBusinessOpenApiGroupAndNotAffectDemoSeedData() throws Exception {
        // 1. OpenAPI 3.1 nhóm 02-business-api-v1 công bố đúng PUT /api/v1/me/target (operationId = api_011)
        mockMvc.perform(get("/v3/api-docs/02-business-api-v1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").value("3.1.0"))
                .andExpect(jsonPath("$.paths['/api/v1/me/target'].put.operationId").value("api_011"))
                .andExpect(jsonPath("$.paths['/api/v1/me/target'].get").doesNotExist());

        // 2. Xác nhận dữ liệu seed T002 hoàn toàn không bị ảnh hưởng bởi thao tác T005A của tài khoản khác
        UUID demoAId = UUID.fromString("10000000-0000-4000-8000-000000000001");
        if (accountRepository.findById(demoAId).isEmpty()) {
            accountRepository.saveAndFlush(new Account(
                    demoAId,
                    "demo-a@example.com",
                    "{disabled}demo-seed-non-loginable:" + demoAId,
                    AccountStatus.ACTIVE,
                    Instant.now(),
                    Instant.now()
            ));
        }
        careerSeedPort.ensureDemoCareerProfile(new CareerSeedCommand(
                demoAId,
                "BACKEND",
                "Intern",
                "N4",
                "Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.",
                List.of(new CareerSeedCommand.ProjectSeedItem(
                        "Lịch mượn sách",
                        3,
                        "Viết REST API mượn và trả sách bằng Java, Spring Boot và PostgreSQL.",
                        null
                ))
        ));

        // Tài khoản A (không phải demoA) tạo target riêng -> demoA vẫn nguyên vẹn rev=1, BACKEND, INTERN, N4
        careerTargetUseCase.upsertCareerTarget(
                accountAId,
                new UpdateCareerTargetRequest("QA_QC", "MIDDLE", "N3", "Mục tiêu kiểm thử tự động tại công ty Nhật."),
                "target-seed-check-000001",
                null,
                "*"
        );

        CareerTarget demoTarget = careerTargetRepository.findByUserIdAndActiveTrue(demoAId).orElseThrow();
        assertThat(demoTarget.getRev()).isEqualTo(1);
        assertThat(demoTarget.getRoleCode()).isEqualTo("BACKEND");
        assertThat(demoTarget.getLevel()).isEqualTo(CareerLevel.INTERN);
        assertThat(demoTarget.getJapaneseLevel()).isEqualTo(JapaneseLevel.N4);
    }
}
