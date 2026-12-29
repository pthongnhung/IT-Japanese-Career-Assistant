# PROJECT_STATUS · Trạng thái thực tế dự án IJCA

> **Cập nhật lần cuối:** 2026-12-29 · **Nhánh tích hợp:** `develop` tại `ac5ec1969345a87e257c9641f9e9961972925e45` (đã gồm `T001`–`T010`) · **Nhánh phát hành:** `main` tại `2200322c5aed19bf4494dbeddbb7debcbd029967`.

---

## 1. Tiến độ theo Task & Giai đoạn

| Phạm vi | Số lượng | Trạng thái thực tế | Ghi chú ngắn |
|---|---:|---|---|
| `T001`–`T003` | 3 | **DONE** | Hạ tầng Docker PG 16, `V1`, OpenAPI 3.1, ArchUnit 7 luật, Design System Pine Teal & Warm Stone, UI kiểm tra kết nối chạy thật |
| `T004` | 1 | **PARTIAL** | Guest `localStorage` chạy thật; API tài khoản `API-010`/`AUX-005` đã kiểm Testcontainers nhưng đang tắt cờ trước S1 (`T029`) |
| `T005`–`T010` | 6 | **PARTIAL / DEMO ONLY (UI)** | Backend + Testcontainers (`100/100` PASS) + Stitch + React đã có; UI thực tế đang chạy `?demo=1` vì 5 cờ API tắt chờ S1 (`T029` + `FR-DATA-001`). Riêng **T010 (`FR-CV-003`)** còn giới hạn chưa chọn lọc từng dữ kiện ngay lúc tạo CV đầu (`API-019` giữ nguyên, chuyển chọn/ẩn mục sang `API-020` ở S3 — không đánh dấu DONE 100%). |
| `T011`–`T056` (GĐ1 còn lại) | 46 | **NOT STARTED** | Đã tổ chức lại thành Vertical Slice **S1–S6** (MVP 7 ngày) trong `ROADMAP.md` |
| `T057`–`T149` (GĐ2–GĐ4) | 93 | **NOT STARTED** | Hoãn sau khi hoàn tất MVP 7 ngày (`S1`–`S6`) |

---

## 2. Trạng thái Feature Flags Backend (`application.yml`)

| Flag | API điều khiển | Trạng thái hiện tại | Điều kiện bật |
|---|---|---|---|
| `app.api.preferences.enabled` | `GET/PUT /api/v1/me/preferences` | `false` | Hoàn tất S1 (Spring Security + JWT `T029`) |
| `app.api.career-target.enabled` | `PUT /api/v1/me/target` | `false` | Hoàn tất S1 |
| `app.api.profile.enabled` | `GET/PUT /api/v1/me/profile` | `false` | Hoàn tất S1 |
| `app.api.job-descriptions.enabled` | `POST /api/v1/job-descriptions`, `GET /api/v1/jobs/{id}`, `PUT .../requirements`, `POST .../matches` | `false` | Hoàn tất S1 (JWT `T029` + `FR-DATA-001` consent) |
| `app.api.cvs.enabled` | `POST/GET /api/v1/cvs`, `GET /api/v1/catalog` | `false` | Hoàn tất S1 |

---

## 3. Trạng thái Database, Môi trường chạy Local & Kiểm thử

- **Migrations trong repository:** `V1` → `V6` (`V1` identity/career, `V2` idempotency, `V3` jd extraction, `V4` jd review, `V5` jd matching, `V6` cv builder).
- **Database local `ijca_db`:** Đã lên Flyway **`V1–V6`** (`17` bảng, xác minh chỉ đọc). AI tuyệt đối không tự chạy migration hay thay đổi dữ liệu trên `ijca_db`.
- **Database local `ijca_manual`:** Chủ dự án đã chạy Spring Boot thành công qua **IntelliJ IDEA**, đạt Flyway **`V1–V6`** (`17` bảng, xác minh chỉ đọc).
- **Môi trường phát triển local hiện tại:** Backend IntelliJ IDEA cổng `8081`, Frontend Vite cổng `5173`, PostgreSQL Docker `ijca-postgres` cổng `5432`.
- **Kiểm thử tự động đã xác minh:** Local: `100/100` Backend (Testcontainers PostgreSQL 16 + `7/7` ArchUnit) + `6/6` Playwright T010 + `8/8` Prod Preview + `129/129` hồi quy T003B–T009 = **`243/243` PASS**. CI (`.github/workflows/ci.yml`): chạy `mvnw verify` + `npm run build` (không thay thế Playwright E2E).
