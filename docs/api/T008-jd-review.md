# T008 · Hợp đồng API Duyệt từng yêu cầu JD & Tạo phiên bản mới (`FR-JD-001` · `AUX-013`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Module sở hữu:** `com.ijca.modules.opportunities`
- **Nhánh làm việc:** `feature/T008-jd-review`
- **Flyway Migration:** `V4__add_jd_review_decisions.sql` (`jd_version.parent_id`, `jd_requirement.source_requirement_id`, bảng bất biến `jd_requirement_decision`)
- **Tham chiếu SRS / OpenAPI:** `FR-JD-001`, `UC-010`, `UX-04`, `AUX-013`, `BR-004`, `BR-005`, `BR-006`, `BR-011`, `BR-018`, `BR-029`, `BR-030`, `TC-049`, `TC-050`.

---

## 1. Endpoint & Phạm vi Hợp đồng

| Endpoint | Mã API (`operationId`) | Trạng thái Backend T008 | Phụ thuộc / Chờ tích hợp |
|---|---|---|---|
| `PUT /api/v1/job-descriptions/{id}/requirements` | `AUX-013` (`aux_013`) | ✅ Đã triển khai đầy đủ trong `JobDescriptionController` (không thêm endpoint ngoài hợp đồng). Trả `200 OK` kèm `ETag: "v<rev>"` và bản mới bất biến | Mặc định **TẮT** (`app.api.job-descriptions.enabled=false`) trước **T029** (JWT). Cổng quyền nội dung `JdContentPermissionPort` mặc định fail-closed (`403`) cho tới khi có **FR-DATA-001** (`data_grant`). |

- **Ý nghĩa tham số `{id}` (kể cả khi `rev > 1`):** `{id}` là `jdVersionId` của phiên bản gốc hiện hành đang rà soát (`v1` khi chốt `v2`, `v2` khi chốt `v3`, ...). Phiên bản mới luôn giữ cùng `root_id`, nối `parent_id = {id}`, tăng `rev = latestRev + 1` và ghi `approved_at`.

---

## 2. Quy tắc kiểm tra, truy vết & chống ghi đè đồng thời

1. **Schema đầu vào chặt chẽ (`additionalProperties: false`):**
   - Body chỉ chứa duy nhất trường `requirements` (mảng `0–100` phần tử).
   - Mỗi phần tử tuân thủ đúng `components.schemas.Requirement`: `id` *(UUID dòng nguồn, tùy chọn)*, `category` (`MUST` | `PREFERRED` | `UNCLEAR`), `text` *(1–500 ký tự, không trống)*, `quote` *(chuỗi trích nguyên văn)*.
   - Mọi trường lạ (`status`, `ownerId`, `startOffset`, `endOffset`, `skillCode`, `draft`, ...) hoặc ID trùng lặp đều bị từ chối bằng **`422 VALIDATION_FAILED`**.
2. **Kiểm tra chủ sở hữu, phiên bản & trích dẫn phía máy chủ:**
   - `{id}` hoặc `requirements[].id` thuộc chủ khác hay không tồn tại → **`404 RESOURCE_NOT_FOUND`** (`BR-004`).
   - `requirements[].id` thuộc cùng chủ nhưng nằm ở phiên bản JD khác → **`422 REQUIREMENT_VERSION_MISMATCH`**.
   - `quote` được đối chiếu trực tiếp với `baseVersion.originalText` phía server:
     - `quote == ""` chỉ hợp lệ khi `category == UNCLEAR` (`startOffset = null, endOffset = null`); nếu nâng lên `MUST`/`PREFERRED` mà không có trích dẫn → **`422 VALIDATION_FAILED`**.
     - Khi `id` khớp dòng nguồn và `quote` giữ nguyên văn → giữ chính xác cặp `(startOffset, endOffset)` gốc (bảo toàn vị trí đúng cho cả câu lặp và emoji). Nếu `quote` không tồn tại trong `originalText` → **`422 VALIDATION_FAILED`**.
3. **Truy vết từng dòng & bất biến phiên bản cũ:**
   - Phiên bản cũ (`v1`, `v2`, ...), các dòng nháp cũ và `jd_extraction_job` cũ **không bao giờ bị sửa hoặc xóa**.
   - Bảng `jd_requirement_decision` ghi bất biến quyết định của mọi dòng nguồn khi chốt bản mới: `CONFIRMED` (giữ nguyên), `EDITED` (đổi nhóm/tiêu chí/trích dẫn), `REMOVED` (bị bỏ khỏi bản mới, `target_requirement_id = NULL`), và `ADDED` (dòng thêm mới không có `source_requirement_id`).
4. **Chống ghi đè đồng thời (`BR-030` vs `AUX-013`), phân biệt `409`/`412` & Idempotency 24 giờ (`BR-011`):**
   - **Khóa tuần tự hóa ghi đồng thời:** Khóa bi quan hàng gốc (`SELECT ... FOR UPDATE` trên `root_id`) tuần tự hóa các yêu cầu chốt đồng thời trên cùng một JD (cùng chủ), trong khi các JD độc lập của các tài khoản khác nhau khóa trên các hàng `root_id` riêng biệt nên không chặn chéo nhau.
   - **Điểm khác biệt giữa `BR-030` và `AUX-013` (Phương án A — giữ nguyên SRS/OpenAPI):**
     - `BR-030` quy định cập nhật dùng phiên bản kỳ vọng, xung đột trả **`412`** và giữ bản nháp phía người dùng.
     - Hợp đồng `AUX-013` trong `docs/ijca/srs/openapi.yaml` chỉ khai báo tham số `id` (path) và `Idempotency-Key` (header bắt buộc), **không khai báo tham số `If-Match`** và liệt kê tường minh mã **`409`** (*"Xung đột trạng thái hoặc khóa chống trùng"*) cùng nhánh `default` (`application/problem+json`).
     - Để vừa tuân thủ chặt chữ ký `AUX-013` (không ép client gửi header ngoài OpenAPI) vừa hỗ trợ `If-Match` theo `BR-030`:
       - **Trả `409 VERSION_CONFLICT` (`fields: ["id"]`)** khi client **không gửi `If-Match`** (luồng mặc định của Frontend) nhưng `{id}` đã bị phiên bản mới hơn thay thế (`baseVersion.rev < latestRev`).
       - **Trả `412 VERSION_CONFLICT` (`fields: ["If-Match"]`)** khi client **chủ động gửi kèm header `If-Match` tùy chọn** nhưng `baseVersion.rev < latestRev` hoặc ETag không khớp `"v<latestRev>"`.
       - **Trả `409 IDEMPOTENCY_CONFLICT` (`BR-011`)** khi cùng `ownerId` + `operation` + `Idempotency-Key` trong 24 giờ nhưng nội dung (`requestHash`) khác yêu cầu trước đó. Khác với `VERSION_CONFLICT` (xung đột phiên bản tài nguyên), `IDEMPOTENCY_CONFLICT` là xung đột tái sử dụng khóa chống trùng với payload khác.
   - **Xử lý thống nhất phía Frontend:** `JobDescriptionApiError.isVersionConflict` nhận diện đồng nhất cả `409 VERSION_CONFLICT` và `412 VERSION_CONFLICT` (tách biệt rõ với `409 IDEMPOTENCY_CONFLICT`), hiển thị cảnh báo xung đột phiên bản và **giữ nguyên toàn bộ bản nháp rà soát** (`reviewItems`, tiêu chí đã sửa, nội dung JD) để người dùng đối chiếu trước khi thao tác lại.
   - **Thứ tự kiểm quyền trước Idempotency (`BR-011`):** Kiểm tra xác thực (`401`/`403`), mục tiêu `BR-005` (`422`), quyền nội dung `BR-006/018` (`403`) và chủ sở hữu `{id}` (`404`) **trước** khi phát lại `Idempotency-Key` (16–128 ký tự, 24 giờ). Cùng khóa + cùng nội dung trả đúng kết quả `200` đã lưu mà không tạo thêm phiên bản.
