package com.ijca.modules.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ijca.modules.identity.api.PreferenceUseCase;
import com.ijca.modules.identity.api.PreferencesResult;
import com.ijca.modules.identity.api.UpdatePreferencesRequest;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.domain.Preference;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.IdempotencyRecordRepository;
import com.ijca.modules.identity.infrastructure.PreferenceRepository;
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

/**
 * Kiểm thử tích hợp đầy đủ cho T004A (FR-LANG-001, API-010, AUX-005, BR-009, BR-015, BR-030)
 * trên PostgreSQL 16 thật (Testcontainers + Flyway V1 & V2).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.api.preferences.enabled=true",
        "springdoc.api-docs.enabled=true"
})
class PreferenceApiIntegrationTest extends PostgresContainerSupport {

    @TestConfiguration
    static class StubAuthConfig {
        @Bean
        @Primary
        MutableTestAccountProvider testAccountProvider() {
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
    private MutableTestAccountProvider authProvider;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PreferenceRepository preferenceRepository;

    @MockitoSpyBean
    private IdempotencyRecordRepository idempotencyRecordRepository;

    @Autowired
    private PreferenceUseCase preferenceUseCase;

    private UUID accountAId;
    private UUID accountBId;
    private UUID pendingAccountId;

    @BeforeEach
    void setUpAccounts() {
        authProvider.clear();
        reset(idempotencyRecordRepository);

        Instant now = Instant.now();
        accountAId = UUID.randomUUID();
        accountBId = UUID.randomUUID();
        pendingAccountId = UUID.randomUUID();

        accountRepository.saveAndFlush(new Account(
                accountAId,
                "pref-a-" + accountAId.toString().substring(0, 8) + "@example.com",
                "{disabled}test-hash:" + accountAId,
                AccountStatus.ACTIVE,
                now,
                now
        ));
        accountRepository.saveAndFlush(new Account(
                accountBId,
                "pref-b-" + accountBId.toString().substring(0, 8) + "@example.com",
                "{disabled}test-hash:" + accountBId,
                AccountStatus.ACTIVE,
                now,
                now
        ));
        accountRepository.saveAndFlush(new Account(
                pendingAccountId,
                "pref-p-" + pendingAccountId.toString().substring(0, 8) + "@example.com",
                "{disabled}test-hash:" + pendingAccountId,
                AccountStatus.PENDING,
                null,
                now
        ));
    }

    @AfterEach
    void cleanUp() {
        authProvider.clear();
        reset(idempotencyRecordRepository);
    }

    @Test
    void shouldRejectUnauthenticatedRequestsWith401ProblemJson() throws Exception {
        mockMvc.perform(get("/api/v1/me/preferences"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.messageKey").value("auth.required"))
                .andExpect(jsonPath("$.traceId").isNotEmpty());

        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-unauth-key-0001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"vi","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void shouldRejectUnverifiedPendingAccountWith403() throws Exception {
        authProvider.authenticateAs(pendingAccountId);

        mockMvc.perform(get("/api/v1/me/preferences"))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("ACCOUNT_FORBIDDEN"));
    }

    @Test
    void shouldCreateReadAndUpdateFourIndependentFieldsWithoutAutoSync() throws Exception {
        authProvider.authenticateAs(accountAId);

        // Chưa tạo -> GET trả 404
        mockMvc.perform(get("/api/v1/me/preferences"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PREFERENCES_NOT_FOUND"));

        // Tạo lần đầu với If-None-Match: *
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-create-first-0001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"vi","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.uiLang").value("vi"))
                .andExpect(jsonPath("$.taskLang").value("ja"))
                .andExpect(jsonPath("$.feedbackLang").value("vi"))
                .andExpect(jsonPath("$.zone").value("Asia/Ho_Chi_Minh"));

        // Đọc lại bằng GET
        mockMvc.perform(get("/api/v1/me/preferences"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.uiLang").value("vi"))
                .andExpect(jsonPath("$.taskLang").value("ja"))
                .andExpect(jsonPath("$.feedbackLang").value("vi"))
                .andExpect(jsonPath("$.zone").value("Asia/Ho_Chi_Minh"));

        // Đổi riêng uiLang từ vi -> ja; giữ nguyên taskLang=ja, feedbackLang=vi, zone=Asia/Ho_Chi_Minh (BR-009)
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-update-uilang-0002")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"ja","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v2\""))
                .andExpect(jsonPath("$.uiLang").value("ja"))
                .andExpect(jsonPath("$.taskLang").value("ja"))
                .andExpect(jsonPath("$.feedbackLang").value("vi"))
                .andExpect(jsonPath("$.zone").value("Asia/Ho_Chi_Minh"));

        // Đổi riêng múi giờ sang Asia/Tokyo, giữ nguyên 3 ngôn ngữ (I18N-03)
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-update-zone-0003")
                        .header(HttpHeaders.IF_MATCH, "\"v2\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"ja","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Tokyo"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v3\""))
                .andExpect(jsonPath("$.uiLang").value("ja"))
                .andExpect(jsonPath("$.taskLang").value("ja"))
                .andExpect(jsonPath("$.feedbackLang").value("vi"))
                .andExpect(jsonPath("$.zone").value("Asia/Tokyo"));
    }

    @Test
    void shouldRejectInvalidLanguageInvalidTimezoneAndMissingFieldsWith422() throws Exception {
        authProvider.authenticateAs(accountAId);

        // Ngôn ngữ không hợp lệ ("en", "VI")
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-invalid-lang-0001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"en","taskLang":"VI","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields[0]").value("uiLang"))
                .andExpect(jsonPath("$.fields[1]").value("taskLang"));

        // Múi giờ không phải IANA hợp lệ (offset cố định +07:00 bị từ chối theo BR-015)
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-invalid-zone-0002")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"vi","taskLang":"ja","feedbackLang":"vi","zone":"+07:00"}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields[0]").value("zone"));

        // Múi giờ IANA không tồn tại
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-invalid-zone-0003")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"vi","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Unknown_City"}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.fields[0]").value("zone"));

        // Thiếu trường bắt buộc (thiếu feedbackLang và zone)
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-missing-fields-0004")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"vi","taskLang":"ja"}
                                """))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.fields[0]").value("feedbackLang"))
                .andExpect(jsonPath("$.fields[1]").value("zone"));

        assertThat(preferenceRepository.findByUserId(accountAId)).isEmpty();
    }

    @Test
    void shouldEnforceIdempotencyKeyValidationReplayAndPayloadConflict409() throws Exception {
        authProvider.authenticateAs(accountAId);

        // Thiếu Idempotency-Key hoặc quá ngắn (< 16 ký tự) -> 400
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "short-key")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"vi","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_IDEMPOTENCY_KEY"));

        String idempotencyKey = "idem-replay-key-000001";
        String body = """
                {"uiLang":"vi","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                """;

        // Lần 1: Tạo thành công (ETag "v1")
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", idempotencyKey)
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""));

        // Lần 2: Gửi lại đúng Idempotency-Key + đúng nội dung -> phát lại 200 ETag "v1" (không lỗi 412, không tăng rev)
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", idempotencyKey)
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.zone").value("Asia/Ho_Chi_Minh"));

        assertThat(preferenceRepository.findByUserId(accountAId).orElseThrow().getRev()).isEqualTo(1);

        // Lần 3: Tái sử dụng cùng Idempotency-Key với nội dung khác -> 409 Conflict
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", idempotencyKey)
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"ja","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Tokyo"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_CONFLICT"));
    }

    @Test
    void shouldReturn412OnVersionConflictAndRejectInvalidPreconditionCombinations() throws Exception {
        authProvider.authenticateAs(accountAId);

        // Tạo v1
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-precond-create-001")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"vi","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""));

        // Gửi cả If-Match lẫn If-None-Match -> 400
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-precond-both-002")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"ja","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_PRECONDITION_HEADERS"));

        // Không gửi cả 2 điều kiện -> 412
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-precond-none-003")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"ja","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("PRECONDITION_REQUIRED"));

        // Gửi If-None-Match: * khi bản ghi đã tồn tại -> 412
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-precond-exists-004")
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"ja","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"));

        // Cập nhật hợp lệ lên v2
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-precond-update-005")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"ja","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v2\""));

        // Gửi If-Match cũ ("v1") khi DB đang là "v2" -> 412 Precondition Failed
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", "idem-precond-stale-006")
                        .header(HttpHeaders.IF_MATCH, "\"v1\"")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"vi","taskLang":"vi","feedbackLang":"ja","zone":"Asia/Tokyo"}
                                """))
                .andExpect(status().isPreconditionFailed())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VERSION_CONFLICT"))
                .andExpect(jsonPath("$.fields[0]").value("If-Match"));
    }

    @Test
    void shouldIsolatePreferencesAndIdempotencyKeysBetweenTwoAccounts() throws Exception {
        String sharedKey = "idem-shared-across-users-001";

        // Tài khoản A lưu vi / ja / vi / Asia/Ho_Chi_Minh
        authProvider.authenticateAs(accountAId);
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", sharedKey)
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"vi","taskLang":"ja","feedbackLang":"vi","zone":"Asia/Ho_Chi_Minh"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""));

        // Tài khoản B dùng đúng cùng chuỗi Idempotency-Key nhưng với cấu hình riêng -> hoàn toàn độc lập
        authProvider.authenticateAs(accountBId);
        mockMvc.perform(put("/api/v1/me/preferences")
                        .header("Idempotency-Key", sharedKey)
                        .header(HttpHeaders.IF_NONE_MATCH, "*")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"uiLang":"ja","taskLang":"vi","feedbackLang":"ja","zone":"Asia/Tokyo"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ETAG, "\"v1\""))
                .andExpect(jsonPath("$.uiLang").value("ja"))
                .andExpect(jsonPath("$.zone").value("Asia/Tokyo"));

        // Đọc lại tài khoản A xác nhận dữ liệu của A không bị ảnh hưởng bởi B
        authProvider.authenticateAs(accountAId);
        mockMvc.perform(get("/api/v1/me/preferences"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.uiLang").value("vi"))
                .andExpect(jsonPath("$.taskLang").value("ja"))
                .andExpect(jsonPath("$.feedbackLang").value("vi"))
                .andExpect(jsonPath("$.zone").value("Asia/Ho_Chi_Minh"));
    }

    @Test
    void shouldHandleConcurrentUpdatesSafelyWithOneSuccessAndOne412Conflict() throws Exception {
        // Tạo bản ghi v1
        preferenceUseCase.updatePreferences(
                accountAId,
                new UpdatePreferencesRequest("vi", "ja", "vi", "Asia/Ho_Chi_Minh"),
                "idem-concurrent-init-001",
                null,
                "*"
        );

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Callable<Object> task1 = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                return preferenceUseCase.updatePreferences(
                        accountAId,
                        new UpdatePreferencesRequest("ja", "ja", "vi", "Asia/Ho_Chi_Minh"),
                        "idem-concurrent-race-001",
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
                return preferenceUseCase.updatePreferences(
                        accountAId,
                        new UpdatePreferencesRequest("vi", "vi", "ja", "Asia/Tokyo"),
                        "idem-concurrent-race-002",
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
            outcomes.add(f1.get(10, TimeUnit.SECONDS));
            outcomes.add(f2.get(10, TimeUnit.SECONDS));

            long successCount = outcomes.stream().filter(o -> o instanceof PreferencesResult).count();
            long conflict412Count = outcomes.stream()
                    .filter(o -> o instanceof ApiException ex && ex.getStatus() == HttpStatus.PRECONDITION_FAILED)
                    .count();

            assertThat(successCount).isEqualTo(1);
            assertThat(conflict412Count).isEqualTo(1);

            Preference persisted = preferenceRepository.findByUserId(accountAId).orElseThrow();
            assertThat(persisted.getRev()).isEqualTo(2);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void shouldRollbackPreferenceUpdateWhenIdempotencyPersistenceFails() {
        // Tạo bản ghi v1 ban đầu
        preferenceUseCase.updatePreferences(
                accountAId,
                new UpdatePreferencesRequest("vi", "ja", "vi", "Asia/Ho_Chi_Minh"),
                "idem-rollback-init-001",
                null,
                "*"
        );

        // Giả lập lỗi DB xảy ra sau khi UPDATE preference đã chạy trong cùng @Transactional
        doThrow(new DataRetrievalFailureException("Simulated failure while writing idempotency_record"))
                .when(idempotencyRecordRepository)
                .saveAndFlush(any());

        String failedKey = "idem-rollback-fail-002";
        org.junit.jupiter.api.Assertions.assertThrows(
                DataRetrievalFailureException.class,
                () -> preferenceUseCase.updatePreferences(
                        accountAId,
                        new UpdatePreferencesRequest("ja", "vi", "ja", "Asia/Tokyo"),
                        failedKey,
                        "\"v1\"",
                        null
                )
        );

        // Xác nhận PostgreSQL đã rollback hoàn toàn: preference vẫn là v1 với giá trị cũ
        Preference afterRollback = preferenceRepository.findByUserId(accountAId).orElseThrow();
        assertThat(afterRollback.getRev()).isEqualTo(1);
        assertThat(afterRollback.getUiLang()).isEqualTo("vi");
        assertThat(afterRollback.getTaskLang()).isEqualTo("ja");
        assertThat(afterRollback.getFeedbackLang()).isEqualTo("vi");
        assertThat(afterRollback.getZone()).isEqualTo("Asia/Ho_Chi_Minh");

        reset(idempotencyRecordRepository);
        assertThat(idempotencyRecordRepository.findByUserIdAndOperationAndIdempotencyKey(
                accountAId, "PUT /api/v1/me/preferences", failedKey
        )).isEmpty();
    }

    @Test
    void shouldExposePreferencesEndpointsInBusinessOpenApiGroupWhenEnabled() throws Exception {
        mockMvc.perform(get("/v3/api-docs/02-business-api-v1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").value("3.1.0"))
                .andExpect(jsonPath("$.paths['/api/v1/me/preferences'].get.operationId").value("aux_005"))
                .andExpect(jsonPath("$.paths['/api/v1/me/preferences'].put.operationId").value("api_010"));
    }
}
