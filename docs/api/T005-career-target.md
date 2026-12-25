# T005A · Hợp đồng API Mục tiêu Ứng tuyển (`FR-PRO-001` · `API-011`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Module sở hữu:** `com.ijca.modules.career`
- **Nhánh làm việc:** `feature/T005-career-target`
- **Tham chiếu SRS / OpenAPI:** `FR-PRO-001`, `UC-005`, `API-011`, `BR-004`, `BR-005`, `BR-030`, `TC-021`, `TC-022`.

---

## 1. Mục tiêu nghiệp vụ & Phạm vi T005A

- Thu thập và lưu trữ **4 trường bắt buộc** xác định mục tiêu ứng tuyển của ứng viên: `roleCode`, `level`, `japaneseLevel` (tự khai, không suy diễn chứng chỉ JLPT), và `goal` (hỗ trợ tiếng Việt & tiếng Nhật).
- Quản lý phiên bản mục tiêu theo kiểu **append-only history** (`revision` tăng dần, hạ cờ `is_active = false` ở bản cũ và giữ nguyên toàn bộ bản ghi cũ để bảo toàn liên kết từ `profile_version` / các đánh giá lịch sử).
- Cung cấp cổng kiểm tra điều kiện tiên quyết **`BR-005`** (`CareerTargetPersonalizationGate`) để các module AI sau này xác minh đủ 4 trường trước khi gọi nhà cung cấp AI.

| Endpoint | Mã API | Trạng thái Backend T005A | Phụ thuộc T029 (JWT Authentication) |
|---|---|---|---|
| `PUT /api/v1/me/target` | `API-011` (`operationId: api_011`) | ✅ Đã triển khai đầy đủ Controller, UseCase, Service, Validation, Role Catalog, Revision/History, Idempotency 24h, ETag `If-Match`/`If-None-Match`, `BR-005` Gate, OpenAPI & Testcontainers | Mặc định **TẮT** (`app.api.career-target.enabled=false`). Ngay cả khi bật, luôn suy ra chủ thể qua `CurrentAccountProvider` (`BR-004`) và trả **`401 Unauthorized`** khi chưa có AccessJWT thật từ T029. |

---

## 2. Kiến trúc triển khai (Modular Monolith)

```text
com.ijca.modules.career
├── api/
│   ├── CareerTargetController.java            # REST Controller duy nhất cho PUT /api/v1/me/target
│   ├── CareerTargetUseCase.java               # Cổng use case cho Controller
│   ├── CareerTargetPersonalizationGate.java   # Cổng công khai kiểm tra điều kiện BR-005 cho module AI
│   ├── ActiveCareerTargetView.java            # DTO công khai liên module (không lộ enum domain)
│   ├── UpdateCareerTargetRequest.java         # Request DTO (4 trường OpenAPI)
│   ├── CareerTargetResponse.java              # Response DTO (targetId, revision)
│   └── CareerTargetResult.java                # Kết quả kèm ETag và cờ replay
├── application/
│   └── CareerTargetService.java               # @Transactional, gọi IdentityAccountQuery & IdempotencyPort
├── domain/
│   ├── CareerRoleCatalog.java                 # Danh mục 15 vị trí IT khởi tạo theo SRS Ch. 4
│   ├── CareerTargetValidationRules.java       # Validation 4 trường + biên độ dài Unicode
│   ├── CareerTarget.java                      # Entity tái sử dụng từ T002 (+ toEtag())
│   ├── CareerLevel.java                       # Enum INTERN..SENIOR tái sử dụng từ T002
│   └── JapaneseLevel.java                     # Enum NONE, N5..N1 tái sử dụng từ T002
└── infrastructure/
    └── CareerTargetRepository.java            # Tái sử dụng từ T002 (+ deactivateActiveIfRevisionMatches)
```

**Giao tiếp liên module & dùng chung hạ tầng (đạt 7/7 quy tắc ArchUnit):**
- `career.application` chỉ gọi `com.ijca.modules.identity.api.IdentityAccountQuery` (kiểm tra tài khoản `ACTIVE` & đã xác minh qua `AccountIdentityView.isVerifiedActive()`) và `com.ijca.modules.identity.api.IdempotencyPort` (tái sử dụng bảng `idempotency_record` Flyway `V2` thông qua `IdempotencyService`, không truy cập nội bộ `identity.infrastructure` hay `identity.domain`).
- Tiện ích thuần HTTP không chứa Repository được đặt tại `com.ijca.shared.api`: `VersionPrecondition` (`If-Match` / `If-None-Match` / `ETag`) và `IdempotencyHeaderSupport` (`Idempotency-Key` 16–128 ký tự & SHA-256). `PreferenceService` (T004A) cũng đã tái sử dụng cùng cơ chế này để tránh lặp mã.
- **Database:** Không cần tạo migration `V3` vì bảng `career_target` (`V1`) và `idempotency_record` (`V2`) đã có đầy đủ cột, CHECK constraint, UNIQUE constraint, Composite FK và Partial Unique Index `uq_career_target_active_user`.

---

## 3. Request & Response JSON mẫu (`PUT /api/v1/me/target`)

### 3.1. Tạo mục tiêu lần đầu (`If-None-Match: *`)

**Headers:**
```http
Content-Type: application/json
Idempotency-Key: target-create-v1-0001
If-None-Match: *
```

**Request Body:**
```json
{
  "roleCode": "BACKEND",
  "level": "INTERN",
  "japaneseLevel": "N4",
  "goal": "Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật."
}
```

**Response (`HTTP 200 OK`, Header `ETag: "v1"`):**
```json
{
  "targetId": "20000000-0000-4000-8000-000000000001",
  "revision": 1
}
```

### 3.2. Cập nhật mục tiêu (`If-Match: "v1"`)

**Headers:**
```http
Content-Type: application/json
Idempotency-Key: target-update-v2-0001
If-Match: "v1"
```

**Request Body (hỗ trợ tiếng Nhật UTF-8):**
```json
{
  "roleCode": "BRSE",
  "level": "JUNIOR",
  "japaneseLevel": "N2",
  "goal": "日本の自社開発企業でブリッジSEとして開発チームと顧客の架け橋になる。"
}
```

**Response (`HTTP 200 OK`, Header `ETag: "v2"`):**
```json
{
  "targetId": "20000000-0000-4000-8000-000000000002",
  "revision": 2
}
```

---

## 4. Danh mục mã vị trí khởi tạo (`CareerRoleCatalog` — SRS Ch. 4)

Quy ước mã: chữ in hoa ASCII, phân tách bằng `_`, khớp CHECK constraint `role_code = UPPER(BTRIM(role_code))` và tương thích seed T002 (`BACKEND`, `FRONTEND`).

| `roleCode` | Tên vị trí theo SRS Ch. 4 | Trạng thái khởi tạo |
|---|---|---|
| `BACKEND` | Backend Developer | `active = true` |
| `FRONTEND` | Frontend Developer | `active = true` |
| `FULLSTACK` | Full-stack Developer | `active = true` |
| `MOBILE` | Mobile Developer | `active = true` |
| `SOFTWARE_ENGINEER` | Software Engineer | `active = true` |
| `QA_QC` | QA/QC | `active = true` |
| `DEVOPS` | DevOps Engineer | `active = true` |
| `CLOUD` | Cloud Engineer | `active = true` |
| `DATA_ENGINEER` | Data Engineer | `active = true` |
| `AI_ML` | AI/ML Engineer | `active = true` |
| `BUSINESS_ANALYST` | Business Analyst | `active = true` |
| `BRSE` | BrSE | `active = true` |
| `IT_COMMUNICATOR` | IT Communicator | `active = true` |
| `SYSTEM_ENGINEER` | System Engineer | `active = true` |
| `PROJECT_MANAGER` | Project Manager | `active = true` |

---

## 5. Quy tắc Validation & Xử lý lỗi (`application/problem+json`)

| Trường | Điều kiện hợp lệ | Mã lỗi khi vi phạm |
|---|---|---|
| `roleCode` | Bắt buộc, không null/rỗng/khoảng trắng; sau khi `UPPER(TRIM)` phải tồn tại và `active = true` trong `CareerRoleCatalog`. Không chấp nhận khóa `role`. | `422` (`VALIDATION_FAILED`, `fields: ["roleCode"]`) |
| `level` | Bắt buộc, đúng 1 trong 5 giá trị: `INTERN`, `FRESHER`, `JUNIOR`, `MIDDLE`, `SENIOR`. | `422` (`VALIDATION_FAILED`, `fields: ["level"]`) |
| `japaneseLevel` | Bắt buộc, đúng 1 trong 6 giá trị tự khai: `NONE`, `N5`, `N4`, `N3`, `N2`, `N1` (không tự suy diễn chứng chỉ JLPT). Không chấp nhận khóa `jlpt`. | `422` (`VALIDATION_FAILED`, `fields: ["japaneseLevel"]`) |
| `goal` | Bắt buộc, hỗ trợ tiếng Việt & tiếng Nhật, độ dài `5–500` ký tự Unicode sau khi cắt khoảng trắng đầu cuối (`trim()`). | `422` (`VALIDATION_FAILED`, `fields: ["goal"]`) |

**Bảng mã HTTP chuẩn (`ProblemResponse`):**
- `400 Bad Request`: `INVALID_IDEMPOTENCY_KEY` (thiếu hoặc ngoài 16–128 ký tự), `INVALID_PRECONDITION_HEADERS` (gửi đồng thời `If-Match` và `If-None-Match`), `INVALID_IF_NONE_MATCH` (`If-None-Match` khác `*`), `MALFORMED_REQUEST_BODY`.
- `401 Unauthorized`: `UNAUTHORIZED` (`auth.required`) — chưa có phiên xác thực.
- `403 Forbidden`: `ACCOUNT_FORBIDDEN` (`account.not_verified_or_inactive`) — tài khoản `PENDING` / chưa xác minh email / không hoạt động.
- `409 Conflict`: `IDEMPOTENCY_CONFLICT` — tái sử dụng cùng `Idempotency-Key` trong 24 giờ với payload khác (hoặc va chạm ghi đồng thời cùng key).
- `412 Precondition Failed`: `PRECONDITION_REQUIRED` (thiếu cả hai header phiên bản) hoặc `VERSION_CONFLICT` (ETag cũ, tạo lần đầu khi đã có mục tiêu, hoặc thua cuộc đua hai cập nhật đồng thời).
- `422 Unprocessable Entity`:
  - `VALIDATION_FAILED` (`career.target.validation.failed`) khi lưu mục tiêu thiếu/sai trường.
  - `CAREER_TARGET_INCOMPLETE` (`career.target.role_code.required_for_personalization` hoặc `career.target.required_for_personalization`) tại cổng `BR-005` (`CareerTargetPersonalizationGate`) trước khi gọi AI.

---

## 6. Quy tắc Revision, Lịch sử & Đồng thời trên PostgreSQL

1. **Tạo lần đầu (`If-None-Match: *`):** Tạo bản ghi `rev = 1`, `is_active = true`, trả `ETag: "v1"`.
2. **Cập nhật (`If-Match: "vN"`):**
   - Thực thi lệnh SQL nguyên tử có flush trước: `UPDATE career_target SET is_active = false WHERE user_id = :userId AND rev = :expectedRev AND is_active = true`.
   - PostgreSQL giữ khóa hàng trên dòng active cũ: nếu hai request cùng gửi `If-Match: "v1"`, chỉ 1 request cập nhật được `1` dòng; request thứ hai nhận `0` dòng và trả **`412 VERSION_CONFLICT`**.
   - Chèn dòng mới (`rev = N + 1`, `is_active = true`) và `saveAndFlush` — không bao giờ vi phạm Partial Unique Index `uq_career_target_active_user`.
   - Bản ghi cũ vẫn nguyên vẹn trong bảng `career_target` (`is_active = false`), bảo toàn liên kết `profile_version.target_id` lịch sử.
   - Ghi `idempotency_record` trong cùng `@Transactional`; nếu bất kỳ bước nào lỗi, toàn bộ giao dịch rollback và khôi phục `is_active = true` cho bản cũ.

---

## 7. Cách kiểm thử & Các phần còn phụ thuộc T029

- **Chạy kiểm thử đầy đủ (Testcontainers PostgreSQL 16 + ArchUnit + OpenAPI):**
  ```powershell
  cd backend
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
  .\mvnw.cmd verify
  ```
- **Phụ thuộc T029 (JWT Authentication):**
  - Trước T029, giữ `app.api.career-target.enabled=false` theo mặc định và không có bean xác thực JWT thật.
  - Khi T029 hoàn thiện Spring Security + `AccessJWT`, cung cấp implementation thật cho `CurrentAccountProvider` đọc subject từ JWT và mở cờ `app.api.career-target.enabled=true` (không cần sửa logic trong `CareerTargetService` hay `CareerTargetController`).
