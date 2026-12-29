# T009 · Hợp đồng API Đối chiếu năng lực theo bằng chứng (`FR-JD-002` · `API-026`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Module sở hữu:** `com.ijca.modules.opportunities` (đọc đúng phiên bản hồ sơ và mục tiêu từ `career` qua cổng công khai `com.ijca.modules.career.api.CareerMatchEvidencePort`)
- **Nhánh làm việc:** `feature/T009-jd-matching`
- **Flyway Migration:** `V5__add_match_result_tables.sql` (`match_result`, `match_result_item` với Composite FK theo `(id, user_id)` và ràng buộc mỗi yêu cầu đã duyệt chỉ tính một lần)
- **Tham chiếu SRS / OpenAPI:** `FR-JD-002`, `UC-010`, `API-026`, `BR-004`, `BR-006`, `BR-007`, `BR-011`, `BR-014`, `BR-018`, `BR-031`, `BR-033`, `TC-051`, `TC-052`.

---

## 1. Endpoint & Phạm vi Hợp đồng

| Endpoint | Mã API (`operationId`) | Trạng thái Backend T009 | Phụ thuộc / Chờ tích hợp |
|---|---|---|---|
| `POST /api/v1/job-descriptions/{id}/matches` | `API-026` (`api_026`) | ✅ Đã triển khai trong `JobDescriptionController` (không thêm endpoint ngoài OpenAPI). Trả `201 Created` kèm `matchId`, tử số, mẫu số, `score` (`null` khi mẫu số = 0) và phân rã từng mục | Mặc định **TẮT** (`app.api.job-descriptions.enabled=false`) trước **T029** (JWT). Cổng quyền nội dung `JdContentPermissionPort` mặc định fail-closed (`403`) cho tới khi có **FR-DATA-001** (`data_grant`). |

---

## 2. Schema đầu vào chặt chẽ & Chống gian lận phía máy chủ

1. **Body chỉ có đúng 3 trường (`additionalProperties: false`):**
   - `profileVersionId` (UUID bắt buộc — đúng phiên bản hồ sơ thuộc cùng chủ)
   - `targetId` (UUID bắt buộc — đúng mục tiêu ứng tuyển thuộc cùng chủ)
   - `requirements` (mảng `0–100` phần tử theo `components.schemas.Requirement`: `id` tùy chọn là ID dòng của phiên bản JD đã duyệt mới nhất, `category`, `text`, `quote`).
   - Không gửi `sourceRequirementId` hay nguyên DTO trả về từ T008 (`startOffset`, `endOffset`, `skillCode`, `draft`, `status`, `ownerId`...); mọi trường thừa bị từ chối bằng **`422 VALIDATION_FAILED`**.
2. **Đối chiếu 1-1 với bộ yêu cầu đã duyệt phía máy chủ:**
   - Phiên bản JD chưa duyệt (`approvedAt == null`, bản nháp T007) → **`422 JD_VERSION_NOT_APPROVED`**.
   - Bớt dòng, thêm dòng → **`422 MATCH_REQUIREMENTS_MISMATCH`**.
   - Đổi nhóm (`MUST` ↔ `PREFERRED`), sửa `text`/`quote` hoặc tráo dòng → **`422 MATCH_REQUIREMENTS_TAMPERED`**.
   - Gửi nhầm ID dòng thuộc phiên bản JD khác của cùng chủ (ví dụ `sourceRequirementId` cũ) → **`422 REQUIREMENT_VERSION_MISMATCH`**.
   - Thiếu `id`: chỉ ghép khi xác định duy nhất trong tập dòng đã duyệt còn lại; nếu trùng nhau không xác định duy nhất → **`422 MATCH_REQUIREMENT_AMBIGUOUS`**.
   - Bất kỳ `jdVersionId`, `profileVersionId`, `targetId` hoặc `requirements[].id` nào thuộc tài khoản khác hay không tồn tại → **`404 RESOURCE_NOT_FOUND`** (`BR-004`).

---

## 3. Quy tắc tính điểm xác định (`rule_version = jd-match-v1`)

1. **Trọng số & công thức (`BR-014`):**
   - `MUST` = `2`, `PREFERRED` = `1`, `UNCLEAR` = `0` (loại khỏi cả tử số và mẫu số).
   - Mức đáp ứng: `MET` = `1`, `PARTIAL` = `0.5` *(chỉ chấm khi nêu rõ phần có căn cứ `matchedPart` và phần còn thiếu `missingPart`)*, `NEEDS_VERIFICATION` = `0`, `MISSING_EVIDENCE` = `0`, `UNCLEAR` = `null`.
   - Tỷ lệ: `score = (100 * numerator) / denominator` (lưu `NUMERIC(7, 4)` không làm tròn sớm; giao diện làm tròn 1 chữ số thập phân `83,3%` VI / `83.3%` JA). Khi `denominator == 0` → `score = null`, `insufficientData = true`, hiển thị `N/A` kèm câu hỏi xác minh (không trả `0%`).
2. **Nguyên tắc bằng chứng (`BR-007`, `BR-031`, `TC-023`, `TC-024`):**
   - Chỉ dùng dữ kiện có nguồn do ứng viên xác nhận (`confirmed = true`); đánh giá trực tiếp trên `criterion` + `quote` sau sửa kể cả khi `skillCode` cũ hoặc trống.
   - Không suy kỹ năng từ danh sách công nghệ (`TECHNOLOGY` / `project.technologies`), không biến dự án học tập/cá nhân/nhóm thành kinh nghiệm làm việc (`WORK_EXPERIENCE`), không biến `JLPT` đang `AWAITING_RESULT`/`PLANNED` hoặc trình độ tự khai ở mục tiêu thành đã đỗ, không suy `SQL` từ `PostgreSQL`, tách biệt `Java` và `JavaScript`.
   - Tách rõ `NEEDS_VERIFICATION` (dữ kiện chờ xác minh) khỏi `MISSING_EVIDENCE` (chưa có bằng chứng); đặt câu hỏi xác minh lịch sự, không kết luận ứng viên thiếu năng lực.
3. **Nguồn thay đổi / bị xóa (`BR-033`) & Idempotency 24 giờ (`BR-011`):**
   - Kiểm tra xác thực (`401`/`403`), quyền nội dung (`403`) và chủ sở hữu mọi ID (`404`) **trước** khi phát lại `Idempotency-Key` (16–128 ký tự, 24 giờ). Retry cùng khóa + cùng nội dung trả cùng `matchId` và không tạo thêm dòng DB; khác nội dung trả **`409 IDEMPOTENCY_CONFLICT`**.
   - Khóa bi quan `SELECT ... FOR UPDATE` trên `jd_version.root_id` tuần tự hóa lưu đồng thời cùng khóa.
   - Khi nguồn thay đổi (có JD/hồ sơ/mục tiêu mới hơn), báo `stale = true`, `rerunRequired = true`, `staleReasons`; khi bằng chứng nguồn bị xóa, đặt `sourceDeleted = true`, `hiddenDueToDeletedSource = true` và ẩn nội dung bằng chứng phụ thuộc.
