# Báo cáo kiểm thử Frontend T005C – Mục tiêu Ứng tuyển (`/onboarding/target`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Nhánh làm việc:** `feature/T005-career-target` (chưa stage/commit/push/merge)
- **Đường dẫn trang mới:** `/onboarding/target` (xem thử Vite DEV tường minh tại `/onboarding/target?demo=1`)
- **Tham chiếu Stitch T005B (đã duyệt thiết kế):**
  - A. `T005-CareerTarget-Form-Desktop-VI` (`d2a6fabdacb84eb5be606bac80207f1d`)
  - B. `T005-CareerTarget-Review-Desktop-VI` (`e9c660cb9d56457c96d0e506030a1a4c`)
  - C. `T005-CareerTarget-Form-Mobile-JA` (`6bb8d27d47ae426194dd22396ee28a44` — bỏ qua nháp `abf4422074b94f46aff85ccbe54dd47d`)
  - D. `T005-CareerTarget-Review-Mobile-JA` (`e6c404df7e864db0a7231c200ac14e7b`)
- **Dữ liệu đo & kết quả JSON:** [`metrics.json`](metrics.json) · `playwright-results.json` và `playwright-prod-results.json` *(dữ liệu Playwright thô lưu cục bộ, không đưa lên Git)*

---

## 1. Tổng hợp kết quả kiểm thử (PASS / FAIL / BLOCKED)

| Bộ kiểm thử / Môi trường | Lệnh chạy | Tổng | PASS | FAIL | BLOCKED | Ghi chú |
|---|---|---:|---:|---:|---:|---|
| **Frontend Production Build** | `npm run build` | 1 | **1** | 0 | 0 | `963ms`, 49 modules, tách chunk `dist/assets/ja-B46ScLMY.js` (`9.49 kB`), không đóng gói test fixture |
| **T005C UI, Responsive & IME (Dev)** | `npx playwright test --config=playwright.t005c.config.js` (`t005c-ui-responsive.spec.js`) | 19 | **19** | 0 | 0 | 16 ma trận 8 viewport × VI/JA × Bước 1 & 2 + 3 kịch bản validation/biên Unicode/emoji/Skip/Edit/I18N-04 CDP IME |
| **T005C Hợp đồng API-011 & Demo (Mock HTTP)** | `npx playwright test --config=playwright.t005c.config.js` (`t005c-api-contract.spec.js`) | 4 | **4** | 0 | 0 | Create `If-None-Match: *`, Update `If-Match`, Retry giữ cùng `Idempotency-Key`, sửa nội dung đổi key mới, chống gửi đúp, mã lỗi 422/412/409/401/403/404/500/mạng & cô lập `?demo=1` |
| **T005C Production Build Preview (`dist/`)** | `npx playwright test --config=playwright.prod.config.js tests/prod-preview/t005c-prod-preview.spec.js` | 1 | **1** | 0 | 0 | Xác minh trên `dist/` (`127.0.0.1:4173`) rằng `/onboarding/target?demo=1` **không** kích hoạt chế độ demo DEV, đổi VI/JA bình thường và chặn lưu không xác thực không gửi `PUT` |
| **Hồi quy T003B + T004C (`npm run test:e2e`)** | `npm run test:e2e` *(đã sao lưu & khôi phục báo cáo T003B/T004C nguyên vẹn)* | 45 | **45** | 0 | 0 | 19/19 T003B + 26/26 T004C giữ nguyên toàn bộ assertion cũ |
| **Luồng lưu thật `PUT /api/v1/me/target` kèm AccessJWT + `TC-021` toàn luồng (mở bước chọn dữ liệu AI)** | — | 1 | 0 | 0 | **1** | **BLOCKED:** Chờ đăng nhập xác minh (**T029**), mở cờ `app.api.career-target.enabled` và màn hình chọn dữ liệu AI (`FR-DATA-001`) |
| **Luồng `TC-022` toàn luồng (đề nghị cá nhân hóa khi thiếu vị trí → 422 không gọi AI)** | — | 1 | 0 | 0 | **1** | **BLOCKED:** Chờ màn hình/API yêu cầu cá nhân hóa AI thực tế (chưa đánh dấu PASS toàn luồng chỉ dựa trên kiểm tra frontend chặn trường trống) |
| **Kiểm thử thủ công trên thiết bị điện thoại thật & bộ gõ Microsoft Japanese IME trên Windows** | — | 1 | 0 | 0 | **1** | **BLOCKED (thủ công):** Playwright chỉ giả lập kích thước Chromium & giao thức CDP `Input.imeSetComposition` |

---

## 2. Kết quả đo Responsive trên 8 Viewport (`scrollWidth/clientWidth`, nút chính vs `innerHeight`, tiến trình)

Tất cả 16 tổ hợp đều đạt `overflow-x !== hidden` trên `html`/`body`, `scrollWidth <= clientWidth` (`0` tràn ngang), `0` lỗi Console/PageError, `0` request `PUT` từ Bước 1, và hàng 2 nhóm tiếng Nhật (`N3`, `N2`, `N1`) nằm thẳng hàng (`jpRow2Aligned = true`).

| Viewport | Ngôn ngữ | Bước 1 trống (`bottom / innerHeight`) | Bước 1 ví dụ ngắn (`bottom / innerHeight`) | Bước 2 (`bottom / innerHeight`) | Tiến trình Bước 1 → Bước 2 (`x, y, w`) | Vùng chạm nhỏ nhất |
|---|---|---:|---:|---:|---|---:|
| `360 × 800` | VI / JA | `767/800` · `833/800` *(cuộn dọc tự nhiên)* | `767/800` · `833/800` | `674/800` · `661/800` | `(33, 88, 294)` → `(33, 88, 294)` | `44px` |
| `390 × 844` | VI / JA | `767/844` · `783/844` | `767/844` · `783/844` | `654/844` · `638/844` | `(33, 88, 324)` → `(33, 88, 324)` | `44px` |
| `430 × 932` | VI / JA | `767/932` · `767/932` | `767/932` · `767/932` | `654/932` · `638/932` | `(33, 88, 364)` → `(33, 88, 364)` | `44px` |
| `768 × 1024` | VI / JA | `596/1024` · `596/1024` | `596/1024` · `616/1024` | `523/1024` · `532/1024` | `(49, 96, 670)` → `(49, 96, 670)` | Desktop/Tablet |
| `1280 × 620` | VI / JA | **`596/620`** · **`596/620`** ✅ | **`596/620`** · **`596/620`** ✅ | **`509/620`** · **`509/620`** ✅ | `(275, 96, 730)` → `(275, 96, 730)` | Desktop |
| `1366 × 650` | VI / JA | **`596/650`** · **`596/650`** ✅ | **`596/650`** · **`596/650`** ✅ | **`509/650`** · **`509/650`** ✅ | `(318, 96, 730)` → `(318, 96, 730)` | Desktop |
| `1536 × 730` | VI / JA | `596/730` · `596/730` | `596/730` · `596/730` | `509/730` · `509/730` | `(403, 96, 730)` → `(403, 96, 730)` | Desktop |
| `1920 × 1080` | VI / JA | `596/1080` · `596/1080` | `596/1080` · `596/1080` | `509/1080` · `509/1080` | `(595, 96, 730)` → `(595, 96, 730)` | Desktop |

---

## 3. Ảnh chụp giao diện React thực tế đối chiếu mẫu A–D

- **A — Desktop `1366 × 650` VI (Bước 1):** `docs/ijca/testing/T005C/screenshots/react-A-form-desktop-1366x650-vi.png`
- **B — Desktop `1366 × 650` VI (Bước 2):** `docs/ijca/testing/T005C/screenshots/react-B-review-desktop-1366x650-vi.png`
- **C — Mobile `390 × 844` JA (Bước 1):** `docs/ijca/testing/T005C/screenshots/react-C-form-mobile-390x844-ja.png`
- **D — Mobile `390 × 844` JA (Bước 2):** `docs/ijca/testing/T005C/screenshots/react-D-review-mobile-390x844-ja.png`
- **Bổ sung Laptop `1280 × 620` VI:** `docs/ijca/testing/T005C/screenshots/react-desktop-1280x620-vi.png`
- **Bổ sung Mobile hẹp `360 × 800` JA:** `docs/ijca/testing/T005C/screenshots/react-mobile-360x800-ja.png`
