# ROADMAP · Kế hoạch Vertical Slice — Phương án A (MVP Tích hợp 7 Ngày)

> **Quyết định đã phê duyệt (2026-12-29):** Áp dụng **Phương án A — MVP tích hợp 7 ngày** (`S1`–`S6`), ưu tiên luồng sử dụng thực tế trên PostgreSQL thật. Giữ nguyên toàn bộ **149 task (`T001`–`T149`)** và **59 FR** để truy vết — không tự ý giảm phạm vi SRS; các chức năng ngoài MVP 7 ngày được ghi nhận rõ trong backlog bên dưới. Riêng `FR-CV-003`: giữ nguyên `API-019` và chuyển chức năng chọn lọc dữ kiện CV sang `S3` (`API-020` / `FR-CV-004`).

---

## S0 · Chốt nền tảng T010 & Thiết lập Quản trị *(Hoàn tất)*
- Đã commit & merge `--ff-only` `T010` (`44` file) vào `develop` (`ac5ec1969345a87e257c9641f9e9961972925e45`).
- Thiết lập `AGENTS.md`, `docs/governance/*` và mở rộng CI cho `develop` trên nhánh `feature/S00-governance-and-ci`.

---

## S1 · Authentication, Spring Security, JWT, Sessions & Data Consent (`Ngày 1–2`)
- **Nhánh:** `feature/S01-auth-consent`
- **Task gốc:** `T027`, `T028`, `T029`, `T030`, `T031`, `T032`, `T033`, `T013`, `T037` (`FR-AUTH-001..007`, `FR-DATA-001`, `API-001..008`, `AUX-002`).
- **Mục tiêu:** Ứng viên đăng ký, xác minh email (local outbox), đăng nhập JWT + Refresh Cookie (xoay & phát hiện dùng lại), quản lý phiên/đăng xuất, quên/đặt lại mật khẩu và cấp/rút quyền sử dụng dữ liệu (`FR-DATA-001`).
- **Backend/DB:** Thêm `spring-boot-starter-security` + JWT + BCrypt, Flyway `V7` (`auth_session`, `auth_token`, `auth_outbox`, `data_consent`), thay `UnauthenticatedAccountProvider` → `SecurityContextAccountProvider`, thay `FailClosedJdContentPermissionPort` → `DataConsentPermissionAdapter`.
- **Frontend/Stitch:** Thiết kế Google Stitch màn hình Auth (`/login`, `/register`, `/verify-email`, `/forgot-password`, `/reset-password`) và Quyền dữ liệu (`/settings/privacy`, `/settings/sessions`); dựng `AuthContext` + `httpClient.js`.
- **Nghiệm thu:** `TC-001..016` PASS trên Testcontainers; sau khi Spring Security bảo vệ toàn bộ `/api/v1/**`, mở khóa an toàn 5 cờ API `T004–T010`.

---

## S2 · App Shell, Routing, Dashboard & Live Wiring T004–T010 (`Ngày 3`)
- **Nhánh:** `feature/S02-app-shell-live-wiring`
- **Task gốc:** `T024` (`FR-DASH-001`, `API-042`) + nối liên thông thật `T004`–`T010` + trả nợ kỹ thuật cốt lõi.
- **Mục tiêu:** Biến các màn hình rời rạc thành **1 sản phẩm thống nhất chạy 100% trên PostgreSQL thật** từ Đăng nhập → Dashboard → Mục tiêu → Hồ sơ → Dán/Duyệt/Đối chiếu JD → Tạo & quản lý CV.
- **Backend:** Triển khai `GET /api/v1/dashboard` (`API-042`), sửa N+1 trong `CvService.listCvs()`, trích `VerifiedAccountGuard` dùng chung thay 5 bản copy `requireVerifiedActiveAccount`.
- **Frontend/Stitch:** Cài `react-router-dom`, áp `React.lazy()` theo route (đưa bundle `< 500 kB`), thiết kế Stitch `AppLayout` (Desktop nav + Mobile bottom nav) và `Dashboard`; thêm nút chuyển trực tiếp giữa Profile → JD → Match → Tạo CV (`/cvs?jdVersionId=...`); chuyển `/` sang `/dashboard` (giữ `/system-check` cho kỹ thuật).
- **Nghiệm thu:** 1 luồng thật xuyên suốt từ Register → Target → Profile → JD → Match → CV lưu PostgreSQL; `dist/` chunk chính `< 500 kB`.

---

## S3 · CV Immutable Versioning, Diff, Restore & PDF Export VI/JA (`Ngày 4`)
- **Nhánh:** `feature/S03-cv-versioning-pdf`
- **Task gốc:** `T011`, `T012`, `T039` (`FR-CV-004`, `FR-CV-007`, `API-020`, `API-023`).
- **Mục tiêu:** Sửa nội dung CV (chọn/ẩn từng dự án, kỹ năng, chứng chỉ — giải quyết trọn vẹn luồng chọn dữ kiện của `FR-CV-003` mà không phá OpenAPI `API-019`), sinh phiên bản bất biến (`If-Match`), so sánh diff, khôi phục bằng bản sao, xuất tải **PDF thật có font tiếng Việt & tiếng Nhật** riêng tư (`BR-004`).
- **Nghiệm thu:** `TC-039`, `TC-045` PASS; chuỗi tiếng Việt có dấu và `自己PR` đọc/tìm được trong PDF; tài khoản khác tải trả `404`.

---

## S4 · Shared `ai_job` Queue, Budget Guard & AI CV Review (`Ngày 5`)
- **Nhánh:** `feature/S04-ai-job-cv-review`
- **Task gốc:** `T014`, `T015`, `T016`, `T017`, `T018`, `T019`, `T040`, `T041` (`FR-AI-001/003/004`, `FR-CV-005/006`, `FR-OPS-001`, `API-013/015/016/021/022/055`).
- **Mục tiêu:** Dựng hàng đợi `ai_job` dùng chung trên PostgreSQL (`FOR UPDATE SKIP LOCKED`) trong module `assistant`, giữ dự toán chi phí, hỗ trợ hủy tác vụ (`API-016`), và AI rà soát CV theo `cv-review.schema.json` + giao diện duyệt từng gợi ý 自己PR sinh phiên bản CV mới bất biến.
- **Nghiệm thu:** `TC-025..032`, `TC-041..044` PASS; hủy tác vụ đang chờ bỏ qua kết quả đến muộn; gợi ý lỗi thời bị từ chối (`409`).

---

## S5 · Mock Interview (3 Lượt + Báo cáo) & Quản lý Đơn Ứng tuyển (`Ngày 6`)
- **Nhánh:** `feature/S05-interview-applications`
- **Task gốc:** `T020`, `T021`, `T022`, `T023`, `T047`, `T048` (`FR-INT-001..003`, `FR-APP-001..002`, `API-027..029`, `API-037..038`, nối `API-042`).
- **Mục tiêu:** Luyện phỏng vấn 3 câu Backend gắn đúng CV + JD + Dự án, lưu từng lượt chống gửi lặp, tạo báo cáo VI + câu mẫu JA; tạo & cập nhật vòng/trạng thái đơn ứng tuyển gắn đúng `cvVersionId` bất biến (`BR-008`); Dashboard hiện đủ chỉ số thực.
- **Nghiệm thu:** `TC-053..058`, `TC-073..076`, `TC-083..084` PASS; 2 vị trí cùng 1 công ty tách 2 đơn độc lập.

---

## S6 · Full-Journey E2E, Hardening & Demo Handover (`Ngày 7`)
- **Nhánh:** `feature/S06-mvp-hardening`
- **Task gốc:** `T025`, `T026`, `T050`, `T051`, `T054` (mức MVP).
- **Mục tiêu:** Tự động hóa Playwright E2E xuyên suốt từ Đăng ký → Lưu đơn trên Backend + PostgreSQL thật, kiểm thử chế độ tắt AI mọi bước thủ công vẫn chạy, rà 8 tổ hợp ngôn ngữ, bàn phím/tương phản, chỉ mục/N+1 và bàn giao bản demo MVP.

---

## Phạm vi chủ động hoãn sau MVP 7 ngày (Roadmap mở rộng GĐ1 đầy đủ → GĐ4)
- **Sau S6 (Hoàn tất GĐ1):** Nhập PDF/DOCX + cách ly quét (`T034–T036`), Email & kính ngữ Nhật (`T045–T046`), Xóa dữ liệu GDPR & DR (`T038`, `T055`), LLM trả phí thật & 160 ca đối kháng (`T042`, `T049`), TLS/Secrets production (`T053`, `T056`).
- **GĐ2 (`T057`–`T092`):** Admin RBAC/MFA/Catalog/Prompt, Rirekisho nâng cao, Gap Plan, Mô phỏng giao tiếp IT, Lịch PV, Thông báo Outbox, GitHub Review, Insights, Ops/Tải S1.
- **GĐ3 (`T093`–`T116`):** Phỏng vấn giọng nói TTS/STT, Kho tin tuyển dụng & gợi ý giải thích được, Tải S2.
- **GĐ4 (`T117`–`T149`):** Chia sẻ có thời hạn & góp ý cố vấn, Đa vùng, Nghiệm thu toàn bộ 59 FR.
