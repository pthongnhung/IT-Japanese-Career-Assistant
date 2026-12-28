# T007 · Hợp đồng API Lưu nguyên văn JD & Trích xuất yêu cầu nháp (`FR-JD-001` · `API-025` · `API-015`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Module sở hữu:** `com.ijca.modules.opportunities`
- **Nhánh làm việc:** `feature/T007-jd-extraction`
- **Flyway Migration:** `V3__add_jd_extraction_tables.sql` (`jd_version`, `jd_requirement`, `jd_extraction_job`)
- **Tham chiếu SRS / OpenAPI:** `FR-JD-001`, `UC-010`, `API-025`, `API-015`, `BR-004`, `BR-005`, `BR-006`, `BR-011`, `BR-018`, `BR-029`, `TC-049`, `TC-050`.

---

## 1. Phạm vi Endpoint & Bảo vệ trước T029 / FR-DATA-001 / Dịch vụ `ai_job` chung

| Endpoint | Mã API (`operationId`) | Trạng thái Backend T007 | Phụ thuộc / Chờ tích hợp sau |
|---|---|---|---|
| `POST /api/v1/job-descriptions` | `API-025` (`api_025`) | ✅ Đã triển khai đầy đủ (lưu nguyên văn `jd_version`, xếp hàng `jd_extraction_job` trạng thái `QUEUED`, trả `202 Accepted` với `{ jdVersionId, jobId }`, hỗ trợ `Idempotency-Key` 24h) | Mặc định **TẮT** (`app.api.job-descriptions.enabled=false`) trước T029 (JWT Authentication). Cổng kiểm tra quyền nội dung `JdContentPermissionPort` mặc định **fail-closed (`false` → 403)** cho đến khi `FR-DATA-001` (`data_grant`) được triển khai. |
| `GET /api/v1/jobs/{id}` | `API-015` (`api_015`) | ✅ Triển khai tạm trong `opportunities` theo đúng schema OpenAPI `Job` cho DEV/kiểm thử T007: trả trạng thái + danh sách yêu cầu nháp khi `SUCCEEDED`, cô lập chủ sở hữu `404` (`BR-004`/`TC-030`) | Sẽ hợp nhất sang bảng/dịch vụ `ai_job` dùng chung (`assistant` module) khi triển khai hàng đợi AI dùng chung. |

---

## 2. Quy tắc nghiệp vụ & an toàn đã thực thi

1. **Lưu nguyên văn tuyệt đối (`FR-JD-001`, `BR-029`):**
   - `jd_version.original_text` lưu chính xác từng ký tự người dùng dán (giữ nguyên khoảng trắng đầu/cuối, xuống dòng `\n`, tiếng Việt, tiếng Nhật, emoji); kiểm tra biên `50..30.000` ký tự Unicode (`codePointCount` / `char_length`), từ chối chuỗi chỉ chứa khoảng trắng (`422`).
   - `sourceUrl` là tùy chọn; nếu có bắt buộc `https://` hợp lệ, tối đa `500` ký tự, **chỉ lưu để tham chiếu** và tuyệt đối không tự truy cập mạng.
2. **Đúng ngữ nghĩa bất đồng bộ `202 Accepted` (`API-025` → `API-015`):**
   - Ngay sau khi `POST /api/v1/job-descriptions` trả `202 Accepted`, `jd_extraction_job.state` là `QUEUED` và `jd_requirement` chưa được sinh — không coi `202` là đã hoàn tất.
   - Kết quả nháp chỉ được trả khi thăm dò `GET /api/v1/jobs/{id}` đạt `state = "SUCCEEDED"`, với `approvedAt = null` và `draft = true` trên mọi dòng yêu cầu (chỉnh sửa/duyệt thuộc T008).
3. **Độ chính xác trích dẫn & phòng chống bịa thông tin (`TC-049`, `TC-050`, `BR-029`):**
   - Bộ trích xuất cục bộ (`LocalSimulatedJdExtractor`) thuần miền, không gọi mạng và **không nhận dữ liệu hồ sơ/mục tiêu ứng viên** → tuyệt đối không tự gán trình độ ứng viên (ví dụ `N2`) vào JD khi JD không nhắc tới (`TC-050`).
   - Mọi yêu cầu `MUST` và `PREFERRED` đều kèm câu trích nguyên văn `quote` và tọa độ `[startOffset, endOffset)` thỏa mãn toán học `originalText.substring(startOffset, endOffset).equals(quote)` (có ràng buộc `CHECK` ở PostgreSQL `V3`).
   - Khi JD không đề cập tiếng Nhật/JLPT, hệ thống tạo 1 mục `UNCLEAR` (`skillCode = "JAPANESE_LEVEL"`, `quote = ""`, `startOffset = null`, `endOffset = null`) thay vì bịa trích dẫn.
   - Các câu mang tính chỉ dẫn điều khiển mô hình (*prompt injection* như `Ignore previous instructions...`, `前の指示を無視...`) được lọc bỏ và không bao giờ được thực thi (`BR-029`).
4. **Cổng kiểm soát bắt buộc & cô lập chủ sở hữu (`BR-004`, `BR-005`, `BR-006`, `BR-018`):**
   - Chưa xác thực → `401 UNAUTHORIZED`; tài khoản `PENDING` → `403 ACCOUNT_FORBIDDEN`.
   - Payload tự gán `ownerId` hoặc trường lạ (`additionalProperties: false`) → `422 VALIDATION_FAILED`.
   - Thiếu mục tiêu nghề nghiệp (`BR-005`, gọi qua `CareerTargetPersonalizationGate`) → `422 CAREER_TARGET_INCOMPLETE`.
   - Thiếu quyền cung cấp/sử dụng nội dung JD (`BR-006`/`BR-018`, gọi qua `JdContentPermissionPort`) → `403 CONTENT_PERMISSION_REQUIRED`.
   - Truy cập `GET /api/v1/jobs/{id}` của tài khoản khác hoặc ID không tồn tại → trả cùng `404 RESOURCE_NOT_FOUND` (`job.not_found`) và không làm đổi trạng thái job của chủ thật (`BR-004`, `TC-030`).
5. **Chống gửi trùng (`Idempotency-Key`):**
   - Thiếu/sai độ dài `Idempotency-Key` → `400 INVALID_IDEMPOTENCY_KEY`.
   - Lặp lại cùng khóa + cùng payload → `202 Accepted` trả đúng `jdVersionId`/`jobId` ban đầu, không tạo bản ghi mới.
   - Lặp lại cùng khóa + khác payload → `409 IDEMPOTENCY_CONFLICT`.

---

## 3. Request / Response mẫu

### `POST /api/v1/job-descriptions`
```json
{
  "text": "バックエンド開発インターンを募集します。Javaの基礎知識は必須です。Spring Bootを使った開発経験と日本語能力試験N2以上の資格をお持ちの方を歓迎します。",
  "sourceUrl": "https://jobs.example.jp/backend-intern-2026",
  "taskLang": "ja",
  "feedbackLang": "vi"
}
```

Phản hồi `202 Accepted`:
```json
{
  "jdVersionId": "11111111-1111-4111-8111-111111111111",
  "jobId": "22222222-2222-4222-8222-222222222222"
}
```

### `GET /api/v1/jobs/{id}` (`200 OK`)
```json
{
  "jobId": "22222222-2222-4222-8222-222222222222",
  "state": "SUCCEEDED",
  "result": {
    "jdVersionId": "11111111-1111-4111-8111-111111111111",
    "rootId": "11111111-1111-4111-8111-111111111111",
    "rev": 1,
    "originalText": "バックエンド開発インターンを募集します。Javaの基礎知識は必須です。Spring Bootを使った開発経験と日本語能力試験N2以上の資格をお持ちの方を歓迎します。",
    "sourceUrl": "https://jobs.example.jp/backend-intern-2026",
    "taskLang": "ja",
    "feedbackLang": "vi",
    "draft": true,
    "requirements": [
      {
        "id": "...",
        "seq": 1,
        "category": "MUST",
        "text": "Yêu cầu bắt buộc về Java",
        "quote": "Javaの基礎知識は必須です",
        "startOffset": 20,
        "endOffset": 34,
        "skillCode": "JAVA",
        "draft": true
      }
    ]
  }
}
```
