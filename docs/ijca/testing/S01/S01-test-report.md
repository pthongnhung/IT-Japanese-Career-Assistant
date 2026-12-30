# Báo cáo Nghiệm thu Kỹ thuật · Sprint S1 (`feature/S01-auth-consent`)

- **Phạm vi:** `T027`–`T033`, `T013`, `T037` (`FR-AUTH-001`..`007`, `FR-DATA-001`, `NFR-SEC-002`, `NFR-PRIV-002`)
- **API triển khai:** `API-001`..`API-008`, `AUX-001`, `AUX-002`, `AUX-003`, `AUX-030`
- **Nhánh:** `feature/S01-auth-consent` (tách từ `develop` `fb864ffe89b26382bde02716d779b11773e23588`)
- **Trạng thái Git:** Chưa stage/commit/push/merge (chờ duyệt Git S1).

---

## 1. Kết quả GitHub Actions CI của Sprint S0 (`develop` `fb864ffe`)

- **Run ID:** `52484565545` (https://github.com/pthongnhung/IT-Japanese-Career-Assistant/actions/runs/52484565545)
- **Frontend (`Node.js 22 & Vite Build`):** ✅ **SUCCESS**
- **Backend (`Java 21, Flyway, Testcontainers, ArchUnit, OpenAPI`):** ❌ **FAILURE (`99/100`)**
  - **Nguyên nhân đã xác minh (`S01-L02`):** `CandidateNoSeedTest.migrationSucceedsFromEmptyDatabaseAndDoesNotLoadDemoSeedWhenDisabled` fail `expected: 0 but was: 3` trên bảng `account` vì trên Linux CI, JUnit chạy `ProfileApiIntegrationTest` trước trên cùng static container `PostgresContainerSupport`.
  - **Đã khắc phục trong S1:** Cấp container PostgreSQL 16 riêng biệt (`ijca_test_noseed`) cho `CandidateNoSeedTest` để luôn kiểm Flyway V1–V7 từ DB thực sự rỗng bất kể thứ tự chạy JUnit trên Windows/Linux.

---

## 2. Kết quả Kiểm thử Tầng 3 Sprint S1

| Hạng mục | Công cụ / Môi trường | Kết quả | Chi tiết bằng chứng |
|---|---|---:|---|
| **Backend + Flyway V7 + ArchUnit + Security** | `.\mvnw.cmd clean verify` (PostgreSQL 16 Testcontainers cô lập) | **113/113 PASS** | `7/7` ArchUnit, `2/2` `TotpVerifierTest`, `8/8` `AuthAndSessionApiIntegrationTest` (`TC-001`..`TC-014` + `50` vector JWT `TC-132`), `2/2` `DataGrantApiIntegrationTest` (`TC-015`/`TC-016` + `100` vòng rút quyền `TC-136`), `1/1` `S1CrossModuleJwtIntegrationTest` (JWT + `FR-DATA-001` thật xuyên T004–T010), `1/1` `CandidateNoSeedTest`, `3/3` `OpenApiLocalDocsEnabledTest`, `89/89` hồi quy T001–T010 |
| **Frontend Production Build** | `npm run build` (Vite 6.4.6) | **PASS (`0` warnings)** | Main chunk `index` giảm từ `501.94 kB` xuống **`323.26 kB`** (`97.58 kB` gzip) nhờ `React.lazy()`; `AuthPage` `11.10 kB`, `DataConsentPage` `9.57 kB`, `SessionsPage` `6.10 kB` |
| **Playwright S1 Real Full-Stack E2E** | Cụm cô lập PG `55432` + JAR `8083` + Vite `5174` (đã tự dọn sau test) | **2/2 PASS** | Đăng ký -> lấy mã dev outbox -> xác minh email -> đăng nhập -> kiểm `0` token trong `localStorage` & `IJCA_REFRESH` HttpOnly ẩn khỏi `document.cookie` -> xoay vòng Refresh (`API-004`) -> cấp/rút/xóa quyền AI (`FR-DATA-001`) -> đổi banner động VI↔JA -> đăng xuất toàn bộ + `8` viewport (`360×800`..`1920×1080`) `0` tràn ngang |
| **Production Preview `dist/`** | `playwright.prod.config.js` (`http://127.0.0.1:4173`) | **9/9 PASS** | `s01-prod-preview.spec.js` + toàn bộ hồi quy `t004c`–`t010` trên bản build `dist/` |
| **Playwright Development Hồi quy (`T003B`–`T010`)** | 7 config Dev Playwright (`http://localhost:5173`, chỉ đọc, đã sao lưu/khôi phục file cũ) | **135/135 PASS** | `T003B+T004C`: `45/45`, `T005C`: `23/23`, `T006`: `14/14`, `T007`: `18/18`, `T008`: `15/15`, `T009`: `14/14`, `T010`: `6/6` |
| **Tổng cộng kiểm thử tự động** | Không cộng trùng; `npm run build` tính riêng là build check | **259/259 PASS** | `113` Backend + `2` S1 Full-Stack E2E + `9` Prod Preview + `135` Dev Regression |

---

## 2b. Phân biệt Thực chạy vs Giới hạn/Phạm vi chờ S2–S4

- **Đã chạy thật End-to-End (PostgreSQL 16 + Spring Security + React):** Đăng ký (`API-001`), gửi lại mã xác minh kèm rate-limit 3/15p (`AUX-001`), xác minh email nguyên tử 1 lần (`API-002`), đăng nhập JWT 600s + Refresh Cookie `HttpOnly; SameSite=Strict` + Admin TOTP MFA 6 chữ số chống phát lại (`API-003`), xoay vòng Refresh & thu hồi họ phiên khi dùng lại (`API-004`), danh sách & thu hồi phiên kèm `404` chéo chủ (`AUX-002`, `API-005`), quên & đặt lại mật khẩu thu hồi toàn bộ phiên (`API-006`, `API-007`), cấp/xem lịch sử/rút quyền AI fail-closed (`API-008`, `AUX-003`, `AUX-030`), nối `DefaultJdContentPermissionPort -> DataGrantQueryPort` và `SecurityContextAccountProvider`.
- **Giới hạn có chủ đích / `PARTIAL` chờ Sprint sau:**
  - **Gửi thư:** Ghi `auth_email_outbox` (`SENT_LOCAL`), chưa kết nối SMTP thật (phạm vi local S1).
  - **`TC-136` & `ai_job`:** Đã kiểm `100` vòng rút quyền trên 4 trạng thái mô phỏng (`QUEUED`, `PRE_SEND`, `IN_FLIGHT`, `PRE_PUBLISH`) qua `DataGrantQueryPort.hasActiveGrantForSource` & `canPublishResult` (`0` gửi mới, `0` xuất bản muộn); worker bất đồng bộ `ai_job` thật sẽ tích hợp tiếp ở **S4**.
  - **5 cờ API `T004`–`T010`:** Giữ nguyên `false` mặc định trong `application.yml`; đã chứng minh liên thông JWT + `FR-DATA-001` thật trong `S1CrossModuleJwtIntegrationTest` và sẽ mở khóa đồng bộ với giao diện App Shell/Dashboard ở **S2**.
  - **Rate-limiter & Public Idempotency Cache:** Lưu trong bộ nhớ tiến trình đơn node (phù hợp MVP).

---

## 3. Ánh xạ Kiểm thử Bắt buộc (`TC-001`..`TC-016`, `TC-132`, `TC-136`)

- **`TC-001` / `TC-002`:** `AuthAndSessionApiIntegrationTest.tc001AndTc002_registerNewAndDuplicateEmailReturnIdentical202WithoutDuplicateAccount` — PASS.
- **`TC-003` / `TC-004`:** `AuthAndSessionApiIntegrationTest.tc003AndTc004_verifyEmailSingleUseConcurrentAndExpiredTokenReturn410` — PASS (chạy đồng thời 2 luồng chỉ đúng 1 thành công, không cấp JWT, dùng lại & hết hạn >30p trả `410`).
- **`TC-005` / `TC-006`:** `AuthAndSessionApiIntegrationTest.tc005AndTc006_candidateLoginAndAdminMfaStrictEnforcement` — PASS (Admin thiếu OTP `403`, sai OTP `401`, dùng lại OTP `401`, đúng OTP `200`).
- **`TC-007` / `TC-008`:** `AuthAndSessionApiIntegrationTest.tc007AndTc008_refreshRotationCsrfOriginCheckAndReuseRevokesEntireFamily` — PASS (dùng lại R1 thu hồi cả `family_id` bằng transaction `REQUIRES_NEW` cam kết vào PostgreSQL).
- **`TC-009` / `TC-010`:** `AuthAndSessionApiIntegrationTest.tc009AndTc010_listSessionsRevokeOwnAndRejectOtherUsersSessionWith404` — PASS (phiên người khác trả `404` theo `BR-004`).
- **`TC-011`..`TC-014`:** `AuthAndSessionApiIntegrationTest.tc011ToTc014_passwordResetIdentical202RevokesAllSessionsAndRejectsExpiredOrSamePassword` — PASS.
- **`TC-015` / `TC-016`:** `DataGrantApiIntegrationTest.tc015AndTc016_failClosedByDefaultGrantThenRevokeAndCrossOwnerIsolation404` — PASS.
- **`TC-132`:** `AuthAndSessionApiIntegrationTest.tc132_fiftyInvalidTamperedExpiredAndRevokedJwtVectorsAllRejectedWith401` — **50/50 vector trả `401`**.
- **`TC-136`:** `DataGrantApiIntegrationTest.tc136_hundredRevokeIterationsAcrossFourProcessingStatesZeroNewSendsAndZeroLatePublishes` — **100/100 vòng `0` gửi mới, `0` xuất bản muộn**.

---

## 4. Hướng dẫn Tự chạy & Kiểm thử S1 trong IntelliJ IDEA (Cô lập khỏi `ijca_db` & `ijca_manual`)

Để bảo toàn nguyên vẹn `ijca_db` và `ijca_manual` (`V1–V6`), tạo thêm database trống `ijca_s1_manual` trong container `ijca-postgres`:

```powershell
docker exec -i ijca-postgres psql -U ijca_user -d postgres -c "CREATE DATABASE ijca_s1_manual;"
```

Cấu hình Run Configuration mới trong IntelliJ IDEA cho `IjcaApplication`:
- **Environment variables:**
  - `DB_NAME=ijca_s1_manual`
  - `SERVER_PORT=8081` (nếu dừng bản cũ) hoặc `SERVER_PORT=8082`
  - `AUTH_COOKIE_SECURE=false` *(chỉ dùng trên HTTP localhost)*
  - `APP_AUTH_DEV_OUTBOX_ENDPOINT_ENABLED=true` *(đọc mã xác minh tại `/internal/dev/auth-outbox/latest?email=...`)*
  - `CORS_ALLOWED_ORIGINS=http://localhost:5173`
- Truy cập giao diện React: `/login`, `/register`, `/verify-email`, `/settings/sessions`, `/settings/privacy`.
