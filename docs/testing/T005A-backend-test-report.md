# Báo cáo kiểm thử Backend T005A – Mục tiêu Ứng tuyển (`API-011`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Nhánh làm việc:** `feature/T005-career-target` (tách từ `develop` tại `e3c870f`)
- **Phạm vi:** Backend T005A (`FR-PRO-001`, `UC-005`, `API-011`, `BR-004`, `BR-005`, `BR-030`, phần Backend của `TC-021` & `TC-022`) + hồi quy toàn bộ T001–T004.
- **Lệnh kiểm thử:** `.\mvnw.cmd verify` (Java `21.0.10`, Spring Boot `3.4.5`, Testcontainers `postgres:16-alpine` / PostgreSQL `16.16`, Flyway `V1` & `V2`).
- **Kết quả Maven verify:** **`BUILD SUCCESS`** trong `47.123 s` — **48/48 tests PASS** (`0 Failures`, `0 Errors`, `0 Skipped`).

---

## 1. Tổng hợp số lượng kiểm thử trước và sau T005A

| Hạng mục | Trước T005A | Sau T005A | PASS | FAIL | BLOCKED | NOT RUN |
|---|---:|---:|---:|---:|---:|---:|
| **ArchUnit (`ModularMonolithArchitectureTest`)** | 7 | 7 | **7** | 0 | 0 | 0 |
| **Spring Context & Health (`IjcaApplicationTests`, `SystemStatusControllerTest`)** | 3 | 3 | **3** | 0 | 0 | 0 |
| **Database & Ownership T002 (`CandidateNoSeedTest`, `CandidateOwnershipIsolationTest`)** | 6 | 6 | **6** | 0 | 0 | 0 |
| **OpenAPI T003A (`OpenApiContractValidationTest`, `OpenApiDisabledByDefaultTest`, `OpenApiLocalDocsEnabledTest`)** | 9 | 9 | **9** | 0 | 0 | 0 |
| **Preferences T004A (`PreferenceApiDisabledByDefaultTest`, `PreferenceApiIntegrationTest`)** | 11 | 11 | **11** | 0 | 0 | 0 |
| **Career Target T005A (`CareerTargetApiDisabledByDefaultTest`, `CareerTargetApiIntegrationTest`)** | 0 | **12** | **12** | 0 | 0 | 0 |
| **Tổng kiểm thử tự động Backend (`.\mvnw.cmd verify`)** | **36** | **48** | **48** | **0** | **0** | **0** |
| **Luồng E2E `TC-021` (màn hình chọn dữ liệu AI + JWT thật)** | — | — | 0 | 0 | **1** | 0 |
| **Luồng E2E `TC-022` (luồng giao diện đề nghị cá nhân hóa AI + JWT thật)** | — | — | 0 | 0 | **1** | 0 |

---

## 2. Chi tiết 12 bài kiểm thử mới của T005A

| # | Lớp / Kịch bản kiểm thử | Kết quả | Nội dung xác minh trên PostgreSQL 16 thật |
|---|---|---|---|
| 1 | `CareerTargetApiDisabledByDefaultTest` — `careerTargetEndpointShouldNotBePubliclyExposedByDefaultBeforeT029` | **PASS** | Khi không bật cờ `app.api.career-target.enabled`, `PUT /api/v1/me/target` trả `404` (không lộ công khai trước T029). |
| 2 | `shouldCreateFirstTargetUpdateWithHistoryPreservationAndKeepProfileVersionLink` | **PASS** | Tạo lần đầu (`If-None-Match: *`, `BACKEND/INTERN/N4`, tiếng Việt có khoảng trắng đầu cuối → `200`, `ETag: "v1"`, `revision: 1`), gắn `profile_version` lịch sử, cập nhật (`If-Match: "v1"`, `BRSE/JUNIOR/N2`, tiếng Nhật → `200`, `ETag: "v2"`, `revision: 2`); kiểm chứng 2 dòng trong DB (chỉ 1 active), bản `v1` nguyên nội dung & `profile_version.target_id` giữ nguyên liên kết tới `v1`. |
| 3 | `shouldValidateMissingSingleAndMultipleFieldsNullBlankAndWrongFieldNamesWith422` | **PASS** | Thiếu từng trường (`roleCode`, `level`, `japaneseLevel`, `goal`), null/rỗng/khoảng trắng, thiếu đồng thời 4 trường, hoặc gửi sai khóa `role`/`jlpt` → trả `422 application/problem+json` kèm đúng mảng `fields`, không ghi bản ghi nào vào DB. |
| 4 | `shouldRejectUnknownOrInactiveRoleCodeAndInvalidEnums` | **PASS** | `roleCode` không tồn tại (`UNKNOWN_ROLE`), `roleCode` đã tắt (`active = false` trong catalog), `level` sai (`PRINCIPAL`), `japaneseLevel` sai (`N6`) → `422` kèm đúng trường vi phạm, không ghi DB. |
| 5 | `shouldEnforceGoalLengthBoundaries4_5_500_501Characters` | **PASS** | `goal` 4 ký tự (sau trim) và 501 ký tự → `422`; đúng 5 ký tự UTF-8 tiếng Nhật (`日本語目標`) và đúng 500 ký tự → `200 PASS`. |
| 6 | `shouldRejectUnauthenticated401AndUnverifiedPending403` | **PASS** | Không có tài khoản xác thực → `401 UNAUTHORIZED`; tài khoản `PENDING` chưa xác minh → `403 ACCOUNT_FORBIDDEN`. |
| 7 | `shouldIsolateTargetsAndIdempotencyKeysBetweenTwoAccounts` | **PASS** | Hai tài khoản A và B tách biệt hoàn toàn dữ liệu mục tiêu và cùng dùng 1 `Idempotency-Key` không va chạm; cập nhật của A (`v2`) không ảnh hưởng đến mục tiêu `v1` của B. |
| 8 | `shouldEnforceIdempotencyValidationReplayConflict409AndVersionPreconditions412` | **PASS** | Key 15 ký tự → `400`; thiếu header phiên bản → `412`; gửi cả `If-Match` & `If-None-Match` → `400`; replay cùng key & payload → `200` cùng `targetId`/`revision`/`ETag` không tăng revision; tái sử dụng key khác payload → `409`; `If-None-Match: *` khi đã có mục tiêu → `412`; ETag cũ `"v1"` khi đang ở `"v2"` → `412`. |
| 9 | `shouldHandleConcurrentUpdatesSafelyWithOneSuccessAndOne412Conflict` | **PASS** | Hai luồng đồng thời (`CountDownLatch`) gọi `If-Match: "v1"` với 2 key khác nhau → đúng 1 thành công (`revision = 2`) và đúng 1 nhận `412 VERSION_CONFLICT`; DB chỉ có đúng 1 dòng `is_active = true`. |
| 10 | `shouldRollbackOldActiveTargetWhenTransactionFails` | **PASS** | Giả lập lỗi `DataRetrievalFailureException` khi lưu `idempotency_record` trong lúc cập nhật `v1 → v2` → transaction rollback nguyên tử, bản `v1` vẫn `is_active = true` và không tồn tại dòng `v2`. |
| 11 | `shouldEnforceBr005PersonalizationGateForTc021AndTc022WithoutInvokingAi` | **PASS** | Kiểm chứng `CareerTargetPersonalizationGate` (`BR-005`): chưa có mục tiêu hoặc thiếu vị trí `roleCode` (`TC-022` Backend) → ném `422 CAREER_TARGET_INCOMPLETE` kèm đúng `fields` và không gọi callback AI; sau khi lưu đủ 4 trường (`TC-021` Backend) → qua cổng trả về `ActiveCareerTargetView`. |
| 12 | `shouldExposeApi011InBusinessOpenApiGroupAndNotAffectDemoSeedData` | **PASS** | Nhóm `02-business-api-v1` công bố đúng `PUT /api/v1/me/target` (`operationId: api_011`) và không có endpoint thừa; thao tác T005A không làm thay đổi dữ liệu seed T002 (`demo-a@example.com`). |

---

## 3. Phân định rõ trạng thái `TC-021` và `TC-022`

- **`TC-021` (lưu đủ 4 trường Backend Intern, N4 → mở bước chọn dữ liệu cho AI):**
  - Phần **Backend API-011 & cổng `BR-005`**: **PASS** (đã kiểm thử tự động trên PostgreSQL 16).
  - Phần **End-to-end toàn luồng**: **BLOCKED** — chưa có giao diện T005B/T005C, bước chọn dữ liệu cho AI (`FR-DATA-001` / các task AI sau) và JWT Authentication (`T029`).
- **`TC-022` (thiếu vị trí khi đề nghị cá nhân hóa → `422`, hỏi vị trí, không gọi AI):**
  - Phần **Backend validation & `CareerTargetPersonalizationGate` (`BR-005`)**: **PASS** (xác minh chính xác `422`, `fields: ["roleCode"]`, không kích hoạt callback AI).
  - Phần **End-to-end toàn luồng**: **BLOCKED** — chưa có luồng giao diện/API gọi trợ lý AI cá nhân hóa và JWT Authentication (`T029`).
