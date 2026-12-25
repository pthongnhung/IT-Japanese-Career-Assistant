# Báo cáo kiểm thử T006 – Quản lý Hồ sơ, Dự án & Dữ kiện (`FR-PRO-002`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Nhánh làm việc:** `feature/T006-profile-projects` (tách từ `develop` tại `8342cf6`)
- **Tham chiếu Stitch:** Desktop VI `260cb6d8e09444f9be55d8777cf5a6e3` · Mobile JA `863b7569ea954f0c819351c60dbd7c9c` (Project `7417728964813785770`, Design System `assets/14990303654192124401`)
- **Dữ liệu đo:** [`metrics.json`](metrics.json) · `playwright-results.json`, `prod-preview-results.json`, `prod-preview-cors-results.json` *(dữ liệu JSON Playwright thô lưu cục bộ, không đưa lên Git)*

---

## 1. Tổng hợp kết quả kiểm thử (Phân tách lượt đầu và lượt rà soát BR-004 & cô lập DB)

| Hạng mục kiểm thử | Hình thức | Lượt đầu T006 | Lượt mới nhất (sau sửa BR-004 & khóa DB) | Ghi chú |
|---|---|---|---|---|
| **Backend (`.\mvnw.cmd verify`)** | Tích hợp thật PostgreSQL 16 (Testcontainers `ijca_test_clean`) + Flyway V1/V2 + ArchUnit 7/7 + OpenAPI 3.1 | 57/57 PASS (`48.5s`) | **59/59 PASS** (`40.7s`) | Thêm kiểm thử `BR-004` (`404` cho ID chủ khác & ID không tồn tại, `403` cho `PENDING`, `401` chưa xác thực, `422` gán `ownerId`, `200` cho ID mới client tạo) và dự án cá nhân 1 người tên thuần Nhật đọc lại bằng `GET` sau `PUT`; khóa `assertConnectedToIsolatedTestContainer` chạy trước mọi `TRUNCATE` |
| **Frontend Production Build (`npm run build`)** | Build thật | PASS (`778ms`) | **PASS** (`835–868ms`) | 52 modules, tách chunk `ja-*.js` |
| **Frontend T006 UI, Responsive, T005 Skip → T006, IME `I18N-04` & Contract Mock (`playwright.t006.config.js`)** | Chromium DEV Demo + HTTP Mock | 13/13 PASS (`22.7s`) | **14/14 PASS** (`22.0s`) | Bổ sung ca kiểm thử client phân biệt rõ HTTP `404` (`BR-004`) với HTTP `403` mà vẫn giữ nguyên bản nháp |
| **Frontend Production Preview `dist/` với đúng CORS (`127.0.0.1:4173`)** | Build `dist/` nối Backend kiểm thử tạm `8082` (`ACAO=http://127.0.0.1:4173`) | 4/4 PASS (`7.9s`, còn log CORS `8081`) | **4/4 PASS** (`8.4s`, **0** lỗi mạng ngoài dự kiến) | 2 T004C + 1 T005C + 1 T006 (`/profile?demo=1` trên `dist/` tắt hoàn toàn demo mode) |
| **Hồi quy T005C (`playwright.t005c.config.js`)** | Chromium | 23/23 PASS (`36.0s`) | **23/23 PASS** | Xác minh lại sau khi cập nhật `vi.js`/`ja.js` |
| **Hồi quy T003B + T004C (`npm run test:e2e`)** | Chromium | 45/45 PASS (`1.1m`) | **45/45 PASS** (`1.2m`) | Xác minh toàn bộ 19 T003B + 26 T004C trên mã cuối cùng, giữ nguyên báo cáo T003B/T004C |
| **`TC-023` & `TC-024` End-to-End có đăng nhập JWT thật → DB thật** | Phụ thuộc T029 | BLOCKED | **BLOCKED** | Backend tích hợp PostgreSQL thật đã PASS; DEV demo `sessionStorage` chỉ kiểm UI; đăng nhập thật chờ **T029** |
| **Kiểm thử thủ công điện thoại thật & Microsoft Japanese IME** | Thủ công | CHƯA KIỂM | **CHƯA KIỂM** | Chờ kiểm thử trực tiếp trên thiết bị thật |

---

## 2. Chênh lệch BR-004 & Cô lập Database đã rà soát và xử lý

1. **Sửa chênh lệch `403` → `404` theo `BR-004`:**
   - **Nguyên nhân:** `ProfileService.verifyIdOwnership` trước đó trả `403 ACCOUNT_FORBIDDEN` (`profile.ownership.violation`) khi U1 tham chiếu ID của U2, trong khi `BR-004` (SRS & `requirements.json`) quy định *"ID của chủ khác trả 404. Thiếu quyền chức năng trả 403. Không cho phép gán ownerId từ đầu vào."*
   - **Khắc phục:**
     - `verifyIdOwnership` và kiểm tra `confirmedIds` không nằm trong `sections` cùng trả **`404 RESOURCE_NOT_FOUND` (`profile.resource.not_found`)** để U1 không phân biệt được ID thuộc U2 với ID không tồn tại.
     - Giữ nguyên **`403 ACCOUNT_FORBIDDEN`** cho tài khoản `PENDING`/chưa xác minh hoặc thiếu quyền chức năng, và **`401 UNAUTHORIZED`** khi chưa xác thực.
     - Chặn payload tự gán `ownerId` (hoặc khóa lạ vi phạm `additionalProperties: false`) tại `UpdateProfileRequest` và `ProfileSectionInput` bằng **`422 VALIDATION_FAILED`**.
     - Cập nhật Frontend (`ProfilePage.jsx`, `vi.js`, `ja.js`) xử lý riêng `404` (`NOT_FOUND`) tách biệt khỏi `403` (`FORBIDDEN`).
2. **Bảo vệ tuyệt đối `ijca_db` local trước `TRUNCATE ... CASCADE`:**
   - Tắt `spring.config.import: ""` trong `application-test.yml` để profile `test` không nạp `.env` local.
   - Thêm hàm khóa `assertConnectedToIsolatedTestContainer(dataSource, jdbcTemplate)` trong `PostgresContainerSupport.java` kiểm tra trực tiếp JDBC URL, cổng ánh xạ động Testcontainers (lượt chạy: `localhost:50251/ijca_test_clean`), `current_database() = ijca_test_clean`, `current_user = ijca_test` và cấm tuyệt đối `ijca_db`/`ijca_user` trước mọi `TRUNCATE`.
   - Đối chiếu thực tế trên container Docker local `ijca-postgres`: `ijca_db` vẫn nguyên vẹn (`2` accounts, `2` profile_versions, `2` profile_projects).
