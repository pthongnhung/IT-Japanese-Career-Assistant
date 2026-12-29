# T010 · Tài liệu API & Kiến trúc Tạo và Quản lý nhiều CV (`FR-CV-003`)

Tài liệu kỹ thuật cho module `documents` và cổng đọc `opportunities.api.JdVersionReadPort` triển khai trong **T010** (`FR-CV-003`, `UC-008`, `API-019`, `AUX-009`, `AUX-026`, `BR-004`, `BR-007`, `BR-008`, `BR-016`, `TC-037`, `TC-038`).

---

## 1. Cấu hình cờ kích hoạt & An toàn trước T029

- Tất cả endpoint của T010 nằm trong `CvController` được bảo vệ bằng `@ConditionalOnProperty(name = "app.api.cvs.enabled", havingValue = "true")`.
- Mặc định trong `application.yml`: `app.api.cvs.enabled: false` (trả `404` khi chưa có lớp JWT Authentication **T029**).
- Flyway `V6__add_cv_builder_tables.sql` chỉ áp dụng trong môi trường kiểm thử cô lập (PostgreSQL 16 Testcontainers), **không** tự chạy lên `ijca_db` cục bộ.

---

## 2. Cơ sở dữ liệu (Flyway `V6__add_cv_builder_tables.sql`)

| Bảng | Vai trò chính | Ràng buộc cốt lõi |
|---|---|---|
| `cv_template` | Kho mẫu CV có phiên bản & trạng thái | `status IN ('PUBLISHED','DEPRECATED')`, cờ `supports_vi` / `supports_ja`, `replacement_template_id`. Seed sẵn 4 mẫu: `it-standard-bilingual-v1` (`VI/JA`, `PUBLISHED`), `rirekisho-jp-v1` (`JA` only, `PUBLISHED`), `shokumu-jp-v1` (`JA` only, `PUBLISHED`), `it-legacy-v0` (`DEPRECATED` → đề xuất `it-standard-bilingual-v1`). |
| `cv` | Thực thể gốc cho từng CV độc lập | `uq_cv_id_user (id, user_id)`, `chk_cv_name_length` (`1–100` ký tự không rỗng), `fk_cv_current_version_owner` (`DEFERRABLE INITIALLY DEFERRED`), index phân trang keyset `(user_id, updated_at DESC, id DESC)`. |
| `cv_version` | Phiên bản CV bất biến (append-only) | `uq_cv_version_cv_rev (cv_id, rev)`, composite FK kiểm tra cùng `user_id` tới `cv`, `parent_id`, `profile_version`, `jd_version` và FK tới `cv_template`; `content` lưu `JSONB` ảnh chụp dữ kiện đã xác nhận. |

---

## 3. Hợp đồng API đã triển khai

### 3.1. `API-019` — `POST /api/v1/cvs` (`operationId: api_019`)

- **Header bắt buộc:** `Idempotency-Key` (`16–128` ký tự, TTL `24h`, khác payload trả `409 IDEMPOTENCY_CONFLICT`).
- **Request Body (`additionalProperties: false`):**
  - Bắt buộc: `name` (`1–100` Unicode code points, không chỉ chứa khoảng trắng), `profileVersionId` (UUID), `templateId` (UUID), `taskLang` (`"vi"` | `"ja"`).
  - Tùy chọn: `jdVersionId` (UUID — `null` để tạo CV chung), `parentId` (UUID phiên bản CV nguồn để sao chép thành một CV mới độc lập).
  - Mọi trường ngoài schema (ví dụ `ownerId`) bị từ chối `422 VALIDATION_FAILED`.
- **Response `201 Created`:** Trả bắt buộc `cvId`, `versionId` cùng `rev` (`1`), `name`, `templateId`, `templateCode`, `templateVersion`, `taskLang`, `profileVersionId`, `profileRev`, `jdVersionId`, `jdRev`, `parentId`, `copiedFromCvId`, `confirmedFactCount`, `excludedUnconfirmedCount`, `excludedPendingCertificationCount`, `content`, `createdAt`.
- **Mã lỗi chuẩn `application/problem+json`:**
  - `400 INVALID_IDEMPOTENCY_KEY` / `MALFORMED_REQUEST_BODY`
  - `401 UNAUTHORIZED`
  - `403 ACCOUNT_NOT_VERIFIED`
  - `404 PROFILE_VERSION_NOT_FOUND` / `JD_VERSION_NOT_FOUND` / `CV_VERSION_NOT_FOUND` / `CV_TEMPLATE_NOT_FOUND` (cô lập chủ sở hữu theo `BR-004`, kiểm tra trước idempotency replay)
  - `409 TEMPLATE_DEPRECATED` (kèm `replacementTemplateId:<uuid>` và `replacementTemplateCode:<code>` trong `fields`, **không tự đổi mẫu ngầm**) / `409 IDEMPOTENCY_CONFLICT`
  - `422 TEMPLATE_LANGUAGE_UNSUPPORTED` (`TC-038`, 0 dòng ghi DB) / `422 PROFILE_NO_CONFIRMED_FACTS` (`BR-007`, 0 dòng ghi DB) / `422 VALIDATION_FAILED`

### 3.2. `AUX-009` — `GET /api/v1/cvs` (`operationId: aux_009`)

- Query tùy chọn: `cursor` (Base64URL `updatedAt|uuid`, sai định dạng trả `400 INVALID_CURSOR`), `query` (`1–100` ký tự tìm không phân biệt hoa/thường theo tên CV).
- Chỉ trả CV thuộc chính chủ (`BR-004`), sắp theo `updatedAt DESC, id DESC`, trả `{ items, nextCursor }`.

### 3.3. `AUX-026` — `GET /api/v1/catalog` (`operationId: aux_026`)

- Query bắt buộc: `kind=CV_TEMPLATE`, `locale=vi|ja` (sai giá trị trả `422 VALIDATION_FAILED`).
- Chỉ trả các mẫu đang `PUBLISHED` với tên & mô tả đã bản địa hóa theo `locale` và cờ `supportsVi` / `supportsJa`.

---

## 4. Rà soát giới hạn nghiệp vụ: Chọn dữ kiện theo từng CV (`FR-CV-003` vs `API-019`)

### 4.1. Hiện trạng đáp ứng
- Trong `SRS.md` (`FR-CV-003`), mục **Luồng chính** nêu *"Chọn mẫu → chọn dữ kiện → điền các trường có nguồn → xem trước → lưu bản đầu"*, nhưng mục **Dữ liệu vào** của `FR-CV-003` và schema `POST /api/v1/cvs` trong `docs/ijca/srs/openapi.yaml` (`additionalProperties: false`) **chỉ định nghĩa đúng 6 trường**: `name`, `profileVersionId`, `templateId`, `taskLang`, `jdVersionId?`, `parentId?` — **không có `selectedFactIds` hay `selectedProjectIds`**.
- Do đó, ở phạm vi T010, hệ thống cho phép **chọn phiên bản hồ sơ nguồn (`profileVersionId`)**, xem trước toàn bộ dữ kiện đã xác nhận được lắp ráp từ phiên bản đó và tự động loại trừ dữ kiện chưa xác nhận / `TECHNOLOGY` / chứng chỉ `AWAITING_RESULT` & `PLANNED` theo `BR-007`. Hệ thống **chưa hỗ trợ tích chọn/bỏ chọn từng dữ kiện riêng lẻ ngay trong request `POST /api/v1/cvs`**.

### 4.2. Ảnh hưởng khi tự động lấy toàn bộ dữ kiện đã xác nhận
- Với ứng viên có nhiều dự án hoặc kỹ năng khác nhau (ví dụ vừa có dự án Web Frontend vừa có dự án Java Backend), CV mới tạo từ `POST /api/v1/cvs` sẽ chứa toàn bộ dữ kiện đã xác nhận của `profileVersionId` thay vì chỉ lọc riêng các dự án liên quan nhất tới JD mục tiêu. Người dùng cần chỉnh sửa chọn lọc nội dung ở bước tiếp theo (`FR-CV-004` / `API-020` — T011).

### 4.3. Phương án đề xuất nếu mở rộng chọn dữ kiện theo từng CV (chưa triển khai ở T010)
- **Phương án 1 (Khuyến nghị — không sửa `API-019`):** Giữ `POST /api/v1/cvs` đúng OpenAPI hiện hành để dựng bản đầu (`rev = 1`) từ toàn bộ dữ kiện đã xác nhận của `profileVersionId`, sau đó dùng `FR-CV-004` (`API-020 POST /api/v1/cvs/{id}/versions`, T011) để ẩn/bỏ/sắp xếp lại từng dự án, kỹ năng, chứng chỉ theo từng vị trí ứng tuyển.
- **Phương án 2 (Mở rộng hợp đồng `API-019` nếu nghiệp vụ yêu cầu chọn ngay lúc tạo):**
  - *OpenAPI & SRS:* Bổ sung có duyệt trường tùy chọn `selectedFactIds` / `selectedProjectIds` (mảng UUID, mặc định `null` = lấy toàn bộ đã xác nhận) trong `openapi.yaml` và `SRS.md`.
  - *Database:* Giữ nguyên `cv_version.content` JSONB (lưu thêm danh sách ID nguồn đã chọn) hoặc bảng liên kết `cv_version_fact` nếu cần truy vết ngược khi xóa dữ kiện nguồn (`BR-033`).
  - *Backend:* Validate mọi ID trong danh sách thuộc đúng `profileVersionId` và cùng `ownerId` (`404` nếu khác chủ theo `BR-004`, `422` nếu ID chưa xác nhận hoặc danh sách rỗng).
  - *Frontend:* Thêm checkbox chọn từng dự án/kỹ năng/chứng chỉ đã xác nhận trong form tạo CV, cập nhật xem trước trực tiếp và gửi kèm khi gọi `POST /api/v1/cvs`.
