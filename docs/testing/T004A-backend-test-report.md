# Báo cáo kiểm thử Backend T004A – Preferences API & Persistence

- **Nhánh làm việc:** `feature/T004-preferences` (tạo từ `develop` ← `main` `2200322`)
- **Môi trường kiểm thử:** Windows 11, Java `21.0.10`, Maven Wrapper `mvnw.cmd`, Spring Boot `3.4.5`, Docker Desktop `29.7.2`, **Testcontainers `1.21.4` + PostgreSQL `16.16` (`postgres:16-alpine`)**.
- **Lệnh đã chạy:**
  ```powershell
  Set-Location "D:\IT_Japanese_Career_Assistant\backend"
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
  .\mvnw.cmd test
  ```

---

## 1. Tổng hợp kết quả kiểm thử tự động (PASS / FAIL / BLOCKED)

| Hạng mục kiểm thử | Trước T004A | Sau T004A | PASS | FAIL | ERROR | SKIPPED | BLOCKED |
|---|---:|---:|---:|---:|---:|---:|---:|
| `ModularMonolithArchitectureTest` (ArchUnit 8 module) | 7 | 7 | 7 | 0 | 0 | 0 | 0 |
| `IjcaApplicationTests` (Spring context + Flyway + Hibernate validate) | 1 | 1 | 1 | 0 | 0 | 0 | 0 |
| `CandidateNoSeedTest` (Flyway V1 + V2 trên DB sạch, 0 seed) | 1 | 1 | 1 | 0 | 0 | 0 | 0 |
| `CandidateOwnershipIsolationTest` (T002 isolation + constraints) | 9 | 9 | 9 | 0 | 0 | 0 | 0 |
| `OpenApiContractValidationTest` (Validate `openapi.yaml`) | 1 | 1 | 1 | 0 | 0 | 0 | 0 |
| `OpenApiDisabledByDefaultTest` | 1 | 1 | 1 | 0 | 0 | 0 | 0 |
| `OpenApiLocalDocsEnabledTest` | 3 | 3 | 3 | 0 | 0 | 0 | 0 |
| `SystemStatusControllerTest` (T001 `/internal/system-check`, `/actuator/health`) | 2 | 2 | 2 | 0 | 0 | 0 | 0 |
| **`PreferenceApiDisabledByDefaultTest` (Mới T004A)** | 0 | 1 | 1 | 0 | 0 | 0 | 0 |
| **`PreferenceApiIntegrationTest` (Mới T004A)** | 0 | 10 | 10 | 0 | 0 | 0 | 0 |
| **Tổng test tự động Backend** | **25** | **36** | **36** | **0** | **0** | **0** | **0** |

*(Tổng thời gian chạy Maven Surefire: `29.629 s`; `0` Failures, `0` Errors, `0` Skipped.)*

### Đối chiếu các kịch bản nghiệp vụ & phi chức năng

| Kịch bản kiểm thử | Trạng thái | Phương thức xác minh |
|---|---|---|
| Đọc và tạo/cập nhật bộ 4 tùy chọn (`GET` & `PUT`) | **PASS** | `shouldCreateReadAndUpdateFourIndependentFieldsWithoutAutoSync` |
| Sự độc lập của 4 trường `uiLang`, `taskLang`, `feedbackLang`, `zone` (`BR-009`, `I18N-03`) | **PASS** | Đổi riêng `uiLang` rồi đổi riêng `zone`, xác nhận không tự đồng bộ |
| Ngôn ngữ không hợp lệ (`"en"`, `"VI"`) → `422` | **PASS** | `shouldRejectInvalidLanguageInvalidTimezoneAndMissingFieldsWith422` |
| Múi giờ không hợp lệ (`"+07:00"`, `"Asia/Unknown_City"`) → `422` (`BR-015`) | **PASS** | `shouldRejectInvalidLanguageInvalidTimezoneAndMissingFieldsWith422` |
| Thiếu dữ liệu bắt buộc → `422` kèm `fields` | **PASS** | `shouldRejectInvalidLanguageInvalidTimezoneAndMissingFieldsWith422` |
| Idempotency-Key (thiếu/ngắn → `400`, phát lại giống payload → `200`, khác payload → `409`) | **PASS** | `shouldEnforceIdempotencyKeyValidationReplayAndPayloadConflict409` |
| Xung đột phiên bản (`If-Match` cũ, `If-None-Match: *` khi đã có, thiếu cả 2 → `412`; cả 2 → `400`) | **PASS** | `shouldReturn412OnVersionConflictAndRejectInvalidPreconditionCombinations` |
| Cập nhật đồng thời 2 luồng trên PostgreSQL 16 (`CountDownLatch`) → 1 thành công + 1 `412` | **PASS** | `shouldHandleConcurrentUpdatesSafelyWithOneSuccessAndOne412Conflict` |
| Cách ly dữ liệu & khóa Idempotency giữa Tài khoản A và Tài khoản B | **PASS** | `shouldIsolatePreferencesAndIdempotencyKeysBetweenTwoAccounts` |
| Rollback giao dịch khi ghi `idempotency_record` thất bại sau khi `UPDATE preference` | **PASS** | `shouldRollbackPreferenceUpdateWhenIdempotencyPersistenceFails` |
| Bảo vệ khi chưa có JWT (mặc định tắt `404`; khi bật trả `401` chưa đăng nhập, `403` chưa xác minh) | **PASS** | `PreferenceApiDisabledByDefaultTest`, `shouldRejectUnauthenticatedRequestsWith401ProblemJson`, `shouldRejectUnverifiedPendingAccountWith403` |
| OpenAPI 3.1 công bố `aux_005` & `api_010` khi bật cờ | **PASS** | `shouldExposePreferencesEndpointsInBusinessOpenApiGroupWhenEnabled` |
| **`TC-019` (đổi UI VI → JA giữ câu trả lời & báo cáo VI trên giao diện)** | **BLOCKED (chờ T004B Frontend)** | Phần Backend độc lập 4 trường đã PASS; kiểm thử biểu mẫu & UI giữ nguyên trạng thái thuộc **T004B**. |
| **`TC-020` (đổi UI khi mất mạng không mất bản nháp và chưa ghi đè tùy chọn)** | **BLOCKED (chờ T004B Frontend)** | Yêu cầu biểu mẫu React giữ bản nháp phía client thuộc **T004B**. |
