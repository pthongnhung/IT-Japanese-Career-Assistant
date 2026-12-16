# T004A · Hợp đồng API Tùy chọn Ngôn ngữ & Múi giờ (`FR-LANG-001`)

**Dự án:** IT Japanese Career Assistant (IJCA)  
**Module sở hữu:** `com.ijca.modules.identity`  
**Tham chiếu SRS / OpenAPI:** `FR-LANG-001`, `UC-004`, `BR-009`, `BR-015`, `BR-030`, `I18N-01..05`, `API-010`, `AUX-005`.

---

## 1. Phạm vi triển khai T004A và phụ thuộc T029 (Authentication)

| Endpoint | Mã API | Trạng thái Backend T004A | Phụ thuộc T029 (JWT Authentication) |
|---|---|---|---|
| `GET /api/v1/me/preferences` | `AUX-005` | ✅ Đã triển khai đầy đủ Service, Repository, Controller, ETag, Exception Handling, OpenAPI & Testcontainers | Mặc định **TẮT** ở runtime (`app.api.preferences.enabled=false`). Ngay cả khi bật để kiểm thử/xem Swagger, luôn yêu cầu danh tính qua `CurrentAccountProvider` và trả **`401 Unauthorized`** khi chưa có JWT thật từ T029. |
| `PUT /api/v1/me/preferences` | `API-010` | ✅ Đã triển khai đầy đủ validation 4 trường độc lập, `Idempotency-Key` (24h), `If-Match`/`If-None-Match` (`412`), cập nhật nguyên tử, rollback & OpenAPI | Tương tự trên: chưa gán tài khoản mặc định, không nhận `userId` từ client; T029 sẽ cung cấp bean `CurrentAccountProvider` đọc subject từ `AccessJWT` và mở cờ `app.api.preferences.enabled=true`. |

---

## 2. Cấu trúc dữ liệu 4 trường độc lập (`BR-009`, `BR-015`, `I18N-03`)

Cả 4 trường đều bắt buộc trong payload `PUT` và **hoàn toàn độc lập** (không tự đồng bộ `taskLang`, `feedbackLang` hay đoán `zone` khi đổi `uiLang`):

```json
{
  "uiLang": "vi",
  "taskLang": "ja",
  "feedbackLang": "vi",
  "zone": "Asia/Ho_Chi_Minh"
}
```

| Trường | Ràng buộc hợp lệ | Lỗi khi vi phạm |
|---|---|---|
| `uiLang` | Bắt buộc, đúng 1 trong 2 giá trị `"vi"` hoặc `"ja"` | `422 Unprocessable Entity` (`VALIDATION_FAILED`, `fields: ["uiLang"]`) |
| `taskLang` | Bắt buộc, đúng 1 trong 2 giá trị `"vi"` hoặc `"ja"` | `422 Unprocessable Entity` (`VALIDATION_FAILED`, `fields: ["taskLang"]`) |
| `feedbackLang` | Bắt buộc, đúng 1 trong 2 giá trị `"vi"` hoặc `"ja"` | `422 Unprocessable Entity` (`VALIDATION_FAILED`, `fields: ["feedbackLang"]`) |
| `zone` | Bắt buộc, tối đa 64 ký tự, nằm trong danh sách IANA TZDB (`ZoneId.getAvailableZoneIds()`). Từ chối offset cố định như `+07:00`, `GMT+7`. | `422 Unprocessable Entity` (`VALIDATION_FAILED`, `fields: ["zone"]`) |

---

## 3. Header HTTP, ETag, Xung đột phiên bản (`412`) & Idempotency (`409`)

### `GET /api/v1/me/preferences` (`AUX-005`)
- **Phản hồi thành công:** `200 OK`, header `ETag: "v<rev>"` (ví dụ `"v1"`), body JSON gồm 4 trường.
- **Lỗi chuẩn `application/problem+json`:**
  - `401 Unauthorized` (`UNAUTHORIZED`) — chưa xác thực.
  - `403 Forbidden` (`ACCOUNT_FORBIDDEN`) — tài khoản chưa xác minh (`PENDING` / `verified_at IS NULL`) hoặc không `ACTIVE`.
  - `404 Not Found` (`PREFERENCES_NOT_FOUND`) — tài khoản chưa lưu bản ghi tùy chọn lần nào.

### `PUT /api/v1/me/preferences` (`API-010`)
- **Header bắt buộc:**
  - `Idempotency-Key`: chuỗi `16–128` ký tự. Ràng buộc theo `(user_id, operation, idempotency_key)` + SHA-256 hash nội dung trong **24 giờ** (bảng PostgreSQL `idempotency_record`, Flyway `V2`).
    - Gửi lại cùng khóa + cùng payload trong 24 giờ → phát lại `200 OK` + `ETag` đã lưu (không tăng `rev`).
    - Tái sử dụng cùng khóa + payload khác trong 24 giờ → **`409 Conflict`** (`IDEMPOTENCY_CONFLICT`).
    - Thiếu hoặc sai độ dài → **`400 Bad Request`** (`INVALID_IDEMPOTENCY_KEY`).
- **Header điều kiện phiên bản (`BR-030` — chỉ gửi 1 trong 2):**
  - `If-None-Match: *` — bắt buộc khi tạo lần đầu; nếu đã tồn tại trả **`412 Precondition Failed`** (`VERSION_CONFLICT`).
  - `If-Match: "v<rev>"` — bắt buộc khi cập nhật bản ghi đã tồn tại; nếu sai phiên bản hoặc bị cập nhật đồng thời trả **`412 Precondition Failed`** (`VERSION_CONFLICT`).
  - Gửi đồng thời cả hai → **`400 Bad Request`** (`INVALID_PRECONDITION_HEADERS`).
  - Không gửi cả hai → **`412 Precondition Failed`** (`PRECONDITION_REQUIRED`).

### Định dạng lỗi chuẩn (`components.schemas.Problem`)

```json
{
  "code": "VERSION_CONFLICT",
  "messageKey": "preferences.version.mismatch",
  "traceId": "tr-a1b2c3d4e5f6",
  "fields": ["If-Match"],
  "retryable": false
}
```

---

## 4. Thay đổi Database (`Flyway`)

- **Không chỉnh sửa `V1__init_identity_and_career_schema.sql`** và tái sử dụng nguyên bảng `preference` (gồm cột `rev`).
- Bổ sung migration tăng tiến `backend/src/main/resources/db/migration/V2__add_idempotency_record_table.sql` tạo bảng `idempotency_record` để lưu khóa chống trùng 24 giờ trong cùng transaction PostgreSQL với thao tác ghi `preference`.
