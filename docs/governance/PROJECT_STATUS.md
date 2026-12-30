# PROJECT_STATUS · Trạng thái thực tế dự án IJCA

> **Cập nhật lần cuối:** 2026-12-30 · **Nhánh tích hợp:** `develop` tại `fb864ffe89b26382bde02716d779b11773e23588` (đã gồm `T001`–`T010` + `S0`) · **Nhánh đang nghiệm thu:** `feature/S01-auth-consent` (chưa commit/merge) · **Nhánh phát hành:** `main` tại `2200322c5aed19bf4494dbeddbb7debcbd029967`.

---

## 1. Tiến độ theo Task & Giai đoạn

| Phạm vi | Số lượng | Trạng thái thực tế | Ghi chú ngắn |
|---|---:|---|---|
| `T001`–`T003` | 3 | **DONE** | Hạ tầng Docker PG 16, `V1`, OpenAPI 3.1, ArchUnit 7 luật, Design System Pine Teal & Warm Stone, UI kiểm tra kết nối chạy thật |
| `T004` | 1 | **PARTIAL** | Guest `localStorage` chạy thật; API tài khoản `API-010`/`AUX-005` đã xác minh với JWT thật ở S1 (`S1CrossModuleJwtIntegrationTest`), cờ bật ở S2 |
| `T005`–`T010` | 6 | **PARTIAL / DEMO ONLY (UI)** | Backend + Testcontainers + JWT thật (`S1CrossModuleJwtIntegrationTest`) đã sẵn sàng; 5 cờ API giữ `false` mặc định cho đến S2 live wiring. Riêng **T010 (`FR-CV-003`)** giữ ghi chú chọn lọc dữ kiện qua `API-020` ở S3. |
| **Sprint S1 (`T027`–`T033`, `T013`, `T037`)** | 9 | **DONE (Chờ duyệt Git)** | Flyway `V7`, Spring Security + `AccessJWT` (10m) + `IJCA_REFRESH` rotation & reuse family revocation + Admin TOTP MFA + Password Reset + `FR-DATA-001` (`API-001`..`008`, `AUX-001`..`003`, `AUX-030`) + Stitch + React UI + `113/113` Backend & `2/2` Real E2E & `9/9` Prod Preview PASS |
| `T011`–`T056` (GĐ1 còn lại) | 37 | **NOT STARTED** | Tiếp tục theo Vertical Slice **S2–S6** trong `ROADMAP.md` |
| `T057`–`T149` (GĐ2–GĐ4) | 93 | **NOT STARTED** | Hoãn sau khi hoàn tất MVP 7 ngày (`S1`–`S6`) |

---

## 2. Trạng thái Feature Flags Backend (`application.yml`)

| Flag | API điều khiển | Trạng thái hiện tại | Điều kiện bật |
|---|---|---|---|
| `app.api.auth.enabled` | `API-001`..`008`, `AUX-001`..`003`, `AUX-030` | **`true`** | Đã triển khai & nghiệm thu trong Sprint S1 |
| `app.api.preferences.enabled` | `GET/PUT /api/v1/me/preferences` | `false` | Bật đồng bộ ở Sprint S2 (live UI wiring) |
| `app.api.career-target.enabled` | `PUT /api/v1/me/target` | `false` | Bật đồng bộ ở Sprint S2 |
| `app.api.profile.enabled` | `GET/PUT /api/v1/me/profile` | `false` | Bật đồng bộ ở Sprint S2 |
| `app.api.job-descriptions.enabled` | `POST /api/v1/job-descriptions`, `GET /api/v1/jobs/{id}`, `PUT .../requirements`, `POST .../matches` | `false` | Bật đồng bộ ở Sprint S2 (đã gắn `DataGrantQueryPort` thật ở S1) |
| `app.api.cvs.enabled` | `POST/GET /api/v1/cvs`, `GET /api/v1/catalog` | `false` | Bật đồng bộ ở Sprint S2 |

---

## 3. Trạng thái Database, Môi trường chạy Local & Kiểm thử

- **Migrations trong repository:** `V1` → **`V7`** (`V7__add_auth_sessions_and_data_grants.sql` chỉ bổ sung, thêm `auth_token`, `auth_session`, `auth_refresh_token`, `auth_mfa_used_otp`, `auth_email_outbox`, `data_grant`, `data_grant_revision` và cột mở rộng `account`).
- **Database local `ijca_db` & `ijca_manual`:** Bảo toàn nguyên vẹn ở Flyway **`V1–V6`** (`17` bảng); AI không chạy `V7` hay sửa dữ liệu trên DB local của chủ dự án.
- **Môi trường phát triển local hiện tại:** Bảo toàn nguyên vẹn IntelliJ IDEA (`8081`), Vite (`5173`), PostgreSQL Docker (`5432`).
- **Kiểm thử tự động đã xác minh (Sprint S1):**
  - Backend: **`113/113` PASS** (`.\mvnw.cmd clean verify`, PostgreSQL 16 Testcontainers cô lập, `7/7` ArchUnit, `50` vector JWT `TC-132`, `100` vòng rút quyền `TC-136`, kiểm thử liên module JWT + `FR-DATA-001` thật).
  - Frontend Build: `npm run build` PASS (`index` giảm từ `501.94 kB` xuống **`323.26 kB`** nhờ `React.lazy()`, `0` cảnh báo).
  - Playwright S1 Real Full-Stack E2E (cụm cô lập `55432`/`8083`/`5174`, đã tự dọn): **`2/2` PASS** (đăng ký -> xác minh -> đăng nhập -> xoay vòng refresh -> cấp/rút/xóa quyền AI -> đăng xuất, `0` token trong `localStorage`, `8` viewport VI/JA `0` tràn ngang).
  - Production Preview `dist/` (`4173`): **`9/9` PASS** (`s01` + hồi quy `t004c`–`t010`).
  - Playwright Development hồi quy (`T003B`–`T010`): **`135/135` PASS** (`45 + 23 + 14 + 18 + 15 + 14 + 6`).
  - Tổng cộng kiểm thử tự động trên mã cuối S1: **`259/259` PASS** (`113` Backend + `2` S1 E2E + `9` Prod Preview + `135` Dev Regression; không tính `npm run build` vào số lượng test).
  - GitHub Actions CI S0 (`Run 52484565545` trên `develop` `fb864ffe`): Frontend PASS, Backend FAIL `1/100` ở `CandidateNoSeedTest` do thứ tự chạy test trên Linux dùng chung container — đã sửa triệt để ở `S01-L02` trong nhánh S1.
