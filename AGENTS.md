# AGENTS.md · Quy ước làm việc AI cho IT Japanese Career Assistant (IJCA)

Tài liệu quy chuẩn gốc cho mọi phiên làm việc AI trên dự án `IT_Japanese_Career_Assistant`. Đọc tệp này cùng các tệp quản trị trong `docs/governance/` trước khi bắt đầu bất kỳ Sprint nào.

---

## 1. Nguồn sự thật & Thứ tự ưu tiên tài liệu

1. **Đặc tả chuẩn (không tự ý sửa nếu chưa được duyệt):** `docs/ijca/srs/SRS.md`, `docs/ijca/srs/openapi.yaml`, `docs/ijca/srs/requirements.json`, `docs/ijca/srs/test-cases.json`, `docs/ijca/srs/traceability.json`.
2. **Quy tắc UI/UX bắt buộc:** `.agents/rules/ijca-stitch-ui.md` và `docs/ijca/stitch/DESIGN.md` (Design System **Pine Teal & Warm Stone**, Project Stitch `7417728964813785770`, Design System `assets/14990303654192124401`).
3. **Quản trị tiến độ & lộ trình hiện hành:**
   - Trạng thái thực tế: `docs/governance/PROJECT_STATUS.md`
   - Lộ trình Vertical Slice: `docs/governance/ROADMAP.md`
   - Phụ thuộc module & feature flags: `docs/governance/DEPENDENCIES.md`
   - Nhật ký lỗi: `docs/governance/ERROR_LOG.md`
   - Nợ kỹ thuật: `docs/governance/TECH_DEBT.md`
   - Cổng chất lượng & kiểm thử 3 tầng: `docs/governance/QUALITY_GATES.md`

---

## 2. Nguyên tắc Kiến trúc, Bảo mật & Dữ liệu bất biến

- **Modular Monolith (8 module):** `identity`, `career`, `documents`, `opportunities`, `practice`, `assistant`, `notifications`, `operations`. Giao tiếp liên module **chỉ qua package `.api` công khai**, giữ sạch **7/7 luật ArchUnit** (`ModularMonolithArchitectureTest`).
- **Tầng `domain` thuần túy:** Không import `.api`, `.application` hay `.infrastructure` (kể cả của module khác).
- **Bảo mật fail-closed:**
  - Không bao giờ bypass Spring Security, JWT, xác minh tài khoản hay `FR-DATA-001` (`data_consent`).
  - Không nhận `ownerId`/`userId` từ client (`additionalProperties: false`); tài nguyên khác chủ trả `404` (`BR-004`).
  - Không lưu/ghi `.env`, mật khẩu, API key, token, dữ liệu cá nhân thật vào Git hay gửi lên Google Stitch.
- **Database & Flyway:**
  - Không sửa migration đã áp dụng (`V1`–`V6` trở đi chỉ append-only).
  - Mọi kiểm thử tích hợp Backend bắt buộc chạy trên **PostgreSQL 16 Testcontainers cô lập** (dùng `PostgresContainerSupport.assertConnectedToIsolatedTestContainer`). Không đụng `ijca_db` local hay xóa Docker volume.
- **Song ngữ Việt – Nhật (SRS Ch. 12):** Giữ độc lập `uiLang`, `taskLang`, `feedbackLang`, `zone`; hỗ trợ IME tiếng Nhật (`I18N-04`); không dịch tên CV hay dữ liệu người dùng nhập; banner/thông báo lưu trạng thái có cấu trúc để dịch động theo `uiLang`.
- **Google Stitch MCP:** Mọi thay đổi giao diện nhìn thấy/tương tác được bắt buộc thiết kế hoặc đọc lại qua Google Stitch MCP trước khi sửa React, xác minh bằng `get_screen` và cập nhật `docs/ijca/stitch/DESIGN.md`.

---

## 3. Chiến lược triển khai Vertical Slice & Tiết kiệm Token

- Triển khai theo **Sprint Vertical Slice** trong `docs/governance/ROADMAP.md` (`1` nhánh feature cho `1` Sprint, ví dụ `feature/S01-auth-consent`), giữ nguyên toàn bộ `149` task (`T001`–`T149`) và `59` FR (`FR-*`, `BR-*`, `API-*`, `TC-*`) để truy vết — **không tự ý giảm phạm vi SRS**.
- Tự thực hiện liền mạch Backend, Stitch, Frontend và kiểm thử thông thường trong phạm vi Sprint đã duyệt; **không dừng xin duyệt từng bước**.
- Ưu tiên tái sử dụng component và thiết kế hiện có; **không tạo thêm logic demo JS trùng lặp** với Backend khi đã có API thật để tích hợp.
- Tách component React gọn (`< 400` dòng khi tạo mới), dùng `React.lazy()` theo route để giữ bundle Vite `< 500 kB`.
- **Giao tiếp ngắn gọn:** Báo cáo trong khung chat tối đa khoảng **500 từ**, không lặp lại báo cáo task cũ, không in log dài khi không có lỗi; lưu chi tiết và bằng chứng trong tài liệu (`docs/`).

---

## 4. Chính sách phân cấp lỗi 4 mức & Điều cấm tuyệt đối (Áp dụng từ Sprint S1)

| Mức độ | Phạm vi | Hành động của AI |
|---|---|---|
| **LOW** | Lỗi biên dịch/import mới viết, selector Playwright, lọc font tĩnh trong test, định dạng JSONB trong assertion, seed dữ liệu test | **Tự sửa ngay**, chạy lại test và ghi đủ mã lỗi, nguyên nhân, phạm vi, trước/sau & bằng chứng vào `docs/governance/ERROR_LOG.md`. |
| **MEDIUM** | Lỗi cục bộ 1 component/service/test không đổi hợp đồng API, DB hay luật `BR-*` (ví dụ: rò kết nối test helper, banner quên dịch động, lỗi responsive) | **Tự sửa trong Sprint**, bổ sung test hồi quy, ghi `ERROR_LOG.md` và nêu ngắn trong báo cáo Sprint. |
| **HIGH** | Mâu thuẫn đặc tả `SRS`/`OpenAPI`/`BR-*`, đổi hợp đồng API, đổi schema migration đã áp, vi phạm `ArchUnit`, đổi ranh giới module hoặc thiết kế bảo mật ngoài kế hoạch Sprint | **DỪNG phần bị ảnh hưởng ngay**, báo cáo ngắn (nguyên nhân, bằng chứng, phương án, rủi ro, file sửa) và **chờ duyệt**. |
| **CRITICAL** | Lỗ hổng bảo mật/auth, rò dữ liệu chéo tài khoản (`BR-004`), lộ bí mật/PII, nguy cơ làm hỏng database local | **DỪNG KHẨN CẤP ngay lập tức**, báo cáo đã che dữ liệu nhạy cảm và **chờ duyệt**. |

- **Quy tắc 2 lần sửa (2-Strike Rule):** Nếu cùng một lỗi (`LOW` hoặc `MEDIUM`) sửa **2 lần chưa thành công** → **DỪNG ngay và báo cáo** cho chủ dự án.
- **Bảo mật trong kế hoạch Sprint:** Các thay đổi bảo mật nằm trong kế hoạch Sprint đã duyệt được triển khai đúng theo SRS; nếu phát hiện lỗ hổng, mâu thuẫn hoặc cần đổi thiết kế bảo mật ngoài kế hoạch phải dừng báo trước.
- **Điều cấm tuyệt đối (không bao giờ tự ý thực hiện):**
  1. Thay đổi yêu cầu nghiệp vụ, hợp đồng API hoặc SRS; thay đổi kiến trúc nền tảng.
  2. Giảm assertion, bỏ qua test hoặc hardcode kết quả để test PASS.
  3. Bypass authentication, authorization hoặc `FR-DATA-001`.
  4. Xóa dữ liệu, reset database/Docker volume, hoặc tự ý chạy migration trên database local của chủ dự án.
  5. Commit, push hoặc merge Git khi chưa được duyệt.

---

## 5. Kiểm thử 3 tầng & Quy tắc Git/CI

- **Tầng 1 (Sau thay đổi nhỏ):** Chạy unit test / spec liên quan.
- **Tầng 2 (Sau hoàn thành chức năng/module):** Chạy integration test (Testcontainers) + `ModularMonolithArchitectureTest` + API contract + Playwright liên quan + `npm run build`.
- **Tầng 3 (Trước khi merge Sprint):** Chạy 1 lần trọn bộ `.\mvnw.cmd clean verify` + full regression Playwright + Production Preview `dist/` + rà soát secret/diff.
- **Phân biệt Local vs CI:** GitHub Actions CI chạy `mvnw verify` + `npm run build` trên `develop`, `main` và `workflow_dispatch`; Playwright E2E chạy cục bộ và `npm run build` **không** thay thế Playwright E2E.
- **Git:** Không dùng `git add .`, không force push, không sửa `main`, không tự commit/push/merge khi chưa có lệnh duyệt Git.
