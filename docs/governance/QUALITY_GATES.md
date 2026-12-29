# QUALITY_GATES · Cổng Chất lượng, Kiểm thử 3 Tầng & Quy tắc Git/CI

Tài liệu chuẩn hóa các điều kiện bắt buộc để tăng tốc độ phát triển bằng AI mà **không đánh đổi** chất lượng code, kiến trúc, bảo mật hay kiểm thử.

---

## 1. Chiến lược kiểm thử 3 tầng

| Tầng | Thời điểm chạy | Lệnh cụ thể | Mục tiêu |
|---|---|---|---|
| **Tầng 1 · Inner Loop** | Sau mỗi thay đổi nhỏ trong Sprint | `.\mvnw.cmd test -Dtest=<TestClass>` hoặc `npx playwright test tests/<sprint>/...` | Phản hồi nhanh `5–25 giây`, bắt lỗi ngay khi viết |
| **Tầng 2 · Feature/Module Gate** | Khi hoàn thành chức năng/module | `.\mvnw.cmd test -Dtest=ModularMonolithArchitectureTest,<ModuleIntegrationTests>` + API contract + Playwright liên quan + `npm run build` | Xác nhận `7/7` ArchUnit, Flyway trên Testcontainers, hợp đồng API và UI/E2E của tính năng mới |
| **Tầng 3 · Pre-Merge Gate** | **1 lần duy nhất trên mã cuối** trước commit/merge nhánh Sprint vào `develop` | `.\mvnw.cmd clean verify` + toàn bộ hồi quy Playwright + Production Preview `dist/` (CORS cô lập) + kiểm tra secret/diff | Bằng chứng nghiệm thu `100%` PASS không bỏ sót |

> **Cấm tuyệt đối:** Không hạ assertion, không bỏ qua test (`@Disabled`/`test.skip`), không hardcode kết quả và không sửa kỳ vọng trái `SRS`/`OpenAPI` để làm test xanh. Nếu cùng một lỗi (`LOW`/`MEDIUM`) sửa **2 lần chưa thành công**, bắt buộc dừng và báo cáo.

### Phân biệt kiểm thử Local và GitHub Actions CI

- **GitHub Actions CI (`.github/workflows/ci.yml`):** Chạy tự động trên `push`/`pull_request` vào `develop` & `main` và `workflow_dispatch`; thực thi Backend (`mvnw verify` gồm Testcontainers PostgreSQL 16, Flyway, ArchUnit, OpenAPI) và Frontend (`npm ci` + `npm run build`).
- **Kiểm thử Local bổ sung:** Playwright E2E, API contract mock, responsive 8 kích thước VI/JA, Chromium CDP IME (`I18N-04`) và Production Preview `dist/` với CORS cô lập. **Lưu ý:** `npm run build` PASS trên CI **không** thay thế kết quả Playwright E2E.

---

## 2. Cổng bảo mật & Dữ liệu bắt buộc

1. **Cô lập chủ sở hữu (`BR-004`):** Mọi endpoint bảo vệ phải kiểm thử 4 ca: `401` (chưa đăng nhập), `403` (chưa xác minh / chưa cấp quyền `FR-DATA-001`), `404` (ID tài nguyên của tài khoản khác), `422` (gửi thừa `ownerId`).
2. **Bảo vệ DB local:** Không bao giờ chạy `TRUNCATE` hay Flyway thử nghiệm lên `ijca_db`; mọi test tích hợp kế thừa `PostgresContainerSupport` và gọi `assertConnectedToIsolatedTestContainer(dataSource, jdbcTemplate)`.
3. **Chống lộ bí mật:** Trước khi commit, quét `git diff --cached` đảm bảo `0` `.env`, `0` API key/token/private key, `0` đường dẫn cá nhân tuyệt đối (`C:\Users\...`).

---

## 3. Cổng giao diện & Song ngữ

- Mọi màn hình mới/sửa đổi đều có Screen ID xác minh qua Google Stitch MCP (`get_screen`) ghi vào `docs/ijca/stitch/DESIGN.md`.
- Kiểm thử đủ `VI` và `JA`, không tràn ngang (`overflowX <= 0`, cấm dùng `overflow-x: hidden` trên `html`/`body`), giữ độc lập `uiLang`/`taskLang`/`feedbackLang`, bảo vệ IME (`I18N-04`), không dùng màu làm dấu hiệu duy nhất (WCAG 2.2 AA).

---

## 4. Quy tắc Git & CI

- **Mô hình nhánh:** `main` (ổn định) ← `develop` (tích hợp) ← `feature/Sxx-<slug>` (mỗi Sprint Vertical Slice 1 nhánh).
- **CI (`.github/workflows/ci.yml`):** Tự động chạy `mvnw verify` (Testcontainers + Flyway + ArchUnit + OpenAPI) và `npm run build` trên cả `develop` và `main` (push + pull_request).
- **Stage & Merge:** Luôn stage chọn lọc bằng `git add -- <file>` (loại trừ ảnh PNG, JSON Playwright thô, `dist/`, `target/`, `.env`), merge vào `develop` bằng `--ff-only` khi có duyệt Git từ chủ dự án.
