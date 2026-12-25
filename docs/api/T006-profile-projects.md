# T006 · Hợp đồng API Quản lý Hồ sơ, Dự án & Dữ kiện (`FR-PRO-002` · `AUX-006` · `API-012`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Module sở hữu:** `com.ijca.modules.career`
- **Nhánh làm việc:** `feature/T006-profile-projects`
- **Tham chiếu SRS / OpenAPI:** `FR-PRO-002`, `UC-005`, `AUX-006`, `API-012`, `BR-004`, `BR-007`, `BR-008`, `BR-011`, `BR-015`, `BR-030`, `BR-031`, `TC-023`, `TC-024`.

---

## 1. Phạm vi Endpoint & Bảo vệ trước T029

| Endpoint | Mã API (`operationId`) | Trạng thái Backend T006 | Phụ thuộc T029 (JWT Authentication) |
|---|---|---|---|
| `GET /api/v1/me/profile` | `AUX-006` (`aux_006`) | ✅ Đã triển khai đầy đủ (cho phép hồ sơ ban đầu trống, trả kèm mục tiêu hiện hành, dự án, kinh nghiệm đi làm, chứng chỉ, dữ kiện đã đạt và lịch sử phiên bản) | Mặc định **TẮT** (`app.api.profile.enabled=false`). Luôn lấy chủ thể từ `CurrentAccountProvider` (`BR-004`), trả `401` khi chưa xác thực, `403` khi tài khoản chưa xác minh/thiếu quyền. |
| `PUT /api/v1/me/profile` | `API-012` (`api_012`) | ✅ Đã triển khai đầy đủ (phiên bản hồ sơ bất biến nối `parentId`, kiểm tra URL HTTPS, ngày địa phương, loại dự án, trạng thái chứng chỉ, phát hiện mâu thuẫn, Idempotency 24h & ETag `If-Match`/`If-None-Match`) | Mặc định **TẮT** (`app.api.profile.enabled=false`) đến khi T029 cung cấp Spring Security + `AccessJWT`. |

---

## 2. Quy tắc nghiệp vụ cốt lõi đã thực thi

1. **Tách biệt dự án học tập/cá nhân/nhóm khỏi kinh nghiệm đi làm (`TC-023`):**
   - Mọi mục `field = "PROJECT"` lưu vào bảng `profile_project` (phân loại `ACADEMIC`, `PERSONAL`, `TEAM`) và không bao giờ tự sinh bản ghi `WORK_EXPERIENCE`.
   - Kinh nghiệm làm việc chính thức chỉ tồn tại khi người dùng chủ động nhập `field = "WORK_EXPERIENCE"`.
2. **Phân biệt trạng thái chứng chỉ & lọc dữ kiện đã đạt (`TC-024`, `BR-007`):**
   - `CERTIFICATION` bắt buộc khai báo `status`: `ACHIEVED` (*Đã đạt*), `AWAITING_RESULT` (*Đang chờ kết quả / Dự thi*), hoặc `PLANNED` (*Dự kiến*).
   - Danh sách `achievedCertifications` và `achievedFacts` **chỉ** bao gồm chứng chỉ có `status = ACHIEVED` **và** `confirmed = true`. Chứng chỉ `AWAITING_RESULT` (ví dụ JLPT N3 đang chờ kết quả) và `PLANNED` tuyệt đối không xuất hiện trong dữ kiện đã đạt kể cả khi `confirmed = true`.
3. **Không suy diễn kỹ năng từ công nghệ dự án / kho mã (`BR-031`):**
   - Mảng `technologies` của `PROJECT` chỉ lưu trong siêu dữ liệu snapshot dự án, không tự tạo bản ghi `SKILL` đã xác nhận.
   - Dữ kiện nguồn `github:*` khi chưa được chủ hồ sơ xác nhận rõ ràng luôn giữ `confirmed = false` và nằm trong `itemsNeedingConfirmation`.
4. **Phiên bản bất biến & kiểm soát đồng thời (`BR-008`, `BR-030`):**
   - Tái sử dụng 100% lược đồ `V1` (`profile_version`, `profile_project`, `profile_fact`, trigger `trg_profile_version_immutable`) và `V2` (`idempotency_record` qua `IdempotencyPort`). Không tạo migration `V3`.
   - Tạo lần đầu gửi `If-None-Match: *` → `rev = 1`, `ETag: "v1"`.
   - Cập nhật gửi `If-Match: "vN"` → hạ cờ `is_current = false` nguyên tử trên bản cũ, chèn phiên bản mới `rev = N + 1` có `parentId` trỏ bản cũ và giữ nguyên toàn bộ bản ghi cũ.
   - Hai cập nhật đồng thời cùng `If-Match: "v1"` → đúng 1 thành công (`v2`) và 1 nhận `412 VERSION_CONFLICT`.
5. **Quyền sở hữu dữ liệu & phân định mã HTTP (`BR-004`):**
   - Chủ thể luôn suy ra từ `CurrentAccountProvider` phía máy chủ; chưa xác thực trả **`401 UNAUTHORIZED`**, tài khoản chưa xác minh/thiếu quyền chức năng trả **`403 ACCOUNT_FORBIDDEN`**.
   - Từ chối mọi payload cố tự gán `ownerId` (hoặc trường lạ vi phạm `additionalProperties: false`) bằng **`422 VALIDATION_FAILED`** (`profile.unknown_fields_not_allowed`).
   - Mọi UUID trong `sections[].id` hoặc `confirmedIds` thuộc tài khoản khác hoặc không tồn tại trong phạm vi chủ sở hữu đều trả **cùng `404 RESOURCE_NOT_FOUND`** (`profile.resource.not_found`) để không tiết lộ sự tồn tại tài nguyên của tài khoản khác; giao dịch dừng nguyên tử, không tạo phiên bản mới và không thay đổi dữ liệu hai bên.
   - ID mới do client sinh để tạo và xác nhận đồng thời trong cùng request (`sections[].id` + `confirmedIds`) vẫn hợp lệ (`200 OK`) khi không trùng ID của tài khoản khác.
6. **Hỗ trợ đầy đủ Unicode Việt – Nhật:**
   - Tự sinh `project_key` và `fact_key` hợp lệ ngay cả khi tên dự án/dữ kiện chỉ chứa ký tự tiếng Nhật (ví dụ `予約管理システム` → `prj-<hash>`).

---

## 3. Request / Response mẫu (`PUT /api/v1/me/profile`)

```json
{
  "sections": [
    {
      "id": "20000000-0000-4000-8000-000000000001",
      "field": "PROJECT",
      "value": "{\"name\":\"Hệ thống đặt lịch phỏng vấn IT\",\"projectCategory\":\"TEAM\",\"teamSize\":4,\"roleName\":\"Backend Developer\",\"contribution\":\"Thiết kế REST API Spring Boot và PostgreSQL.\",\"evidenceUrl\":\"https://github.com/example/booking-api\",\"startDate\":\"2025-09\",\"endDate\":\"2025-12\"}",
      "locator": "manual",
      "confirmed": true
    }
  ],
  "confirmedIds": ["20000000-0000-4000-8000-000000000001"]
}
```

**Response (`HTTP 200 OK`, Header `ETag: "v1"`):**
```json
{
  "profileVersionId": "99999999-0000-4000-8000-000000000001",
  "revision": 1,
  "parentId": null,
  "targetId": null,
  "itemsNeedingConfirmation": [],
  "contradictions": [],
  "projectCount": 1,
  "workExperienceCount": 0,
  "achievedCertificationCount": 0
}
```

---

## 4. Chạy kiểm thử Backend

```powershell
cd backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
.\mvnw.cmd verify
```
