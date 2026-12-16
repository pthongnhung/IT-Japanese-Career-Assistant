# Báo cáo nghiệm thu Responsive T003B – So sánh Before / After (Playwright Chromium)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Trạng thái nghiệm thu T003B:** ✅ **ĐÃ NGHIỆM THU** (Desktop + Mobile Stitch chính thức, React responsive dùng chung, Production Build PASS, Playwright **19/19 PASS**).
- **Google Stitch Project:** `IT Japanese Career Assistant` (`7417728964813785770`) — https://stitch.withgoogle.com/projects/7417728964813785770
- **Design System:** `IJCA Pine Teal & Warm Stone Minimalist Design System` (`assets/14990303654192124401`)
- **Màn hình Stitch chính thức đã chốt:**
  - **Desktop chính thức:** `T003-System-Check-Laptop-Minimal` (`b696de555d1842088b05b1c1a003505e`)
  - **Mobile chính thức:** `T003-System-Check-Mobile` (`6afbb687d0c04386921c4c1aced32664`, `390 × 884px`, tiếng Nhật)
- **Dữ liệu kiểm thử sau chỉnh sửa (lưu trong Git):**
  - [`after/metrics.json`](after/metrics.json)
  - [`after/playwright-results.json`](after/playwright-results.json)
- **Ảnh chụp Before/After & ảnh tham chiếu Stitch (giữ tại máy local, không đưa vào Git để tránh phình dung lượng repo):**
  - `docs/ijca/testing/T003B/before/screenshots/` (30 ảnh PNG trước chỉnh sửa)
  - `docs/ijca/testing/T003B/after/screenshots/` (30 ảnh PNG sau chỉnh sửa)
  - `docs/ijca/testing/T003B/stitch-ref/` (ảnh xem trước tham chiếu tải từ Stitch)

---

## 1. Kết quả Playwright E2E và Production Build (tách riêng)

| Hạng mục | Lệnh đã chạy | Kết quả thực tế |
|---|---|---|
| **Production Build Frontend** | `npm run build` (`frontend/`) | **PASS** (`vite build` hoàn tất trong `1.25s`, 35 modules, bundle JS `245.33 kB`, CSS `15.14 kB`) |
| **Playwright E2E Responsive** | `npm run test:e2e` (`frontend/`, Chromium độc lập `chromium-1259`) | **19/19 PASS** (`53.0s`, `0` FAIL, `0` SKIPPED, `0` BLOCKED) — gồm 16 kịch bản 8 kích thước × VI/JA + 3 kịch bản giả lập mạng (`Loading`, `Backend Error`, `DB Degraded`) kèm toàn bộ regression assertion bổ sung |

---

## 2. Bảng so sánh Before / After

| Tiêu chí đo đạc (Chromium thực tế) | Before (Trước sửa) | After (Sau sửa) | Kết quả |
|---|---|---|---|
| **Tổng kết Playwright (19 kịch bản)** | `13 PASS / 6 FAIL` (FAIL cả 6 Mobile) | **`19 PASS / 0 FAIL`** (kèm thêm regression assertions) | ✅ Đạt |
| **`html` / `body` `overflow-x` mặc định** | `hidden / hidden` | **`visible / visible`** | ✅ Đạt |
| **Tràn ngang thực tế (`scrollWidth / clientWidth`)** | `0` tràn (chỉ khi override) | **`0` tràn tự nhiên** trên cả 8 kích thước (JSON đóng & mở) | ✅ Đạt |
| **Chiều cao Header Mobile / Desktop** | `65px` / `65px` | **`57px` (`56px + 1px border`) / `65px` (`64px + 1px border`)** | ✅ Đạt |
| **Cắt tên ứng dụng trên Header (`360 / 390 / 430px`)** | Cắt dấu `...` (`208 > 131 / 161 / 201px`) | **Không cắt (`0px`)** — xuống 2 dòng gọn ở `360px`, 1 dòng ở `390–430px+` | ✅ Đạt |
| **Vùng chạm nút chuyển ngôn ngữ Mobile** | `29px` (nhỏ) | **`44 × 44px`** (`VI` / `日本語` trên Mobile, `Tiếng Việt` / `日本語` trên `sm:`+) | ✅ Đạt |
| **Chiều cao nút CTA chính trên Mobile / Desktop** | `42px` / `42px` | **`44px` (full-width) / `42px` (`sm:w-auto`)** | ✅ Đạt |
| **Ngắt từ `ServiceRow` (`360px`)** | `word-break: break-all` (cắt đôi `Actuator Hea/lth`) | **`word-break: normal`** (`break-words [overflow-wrap:anywhere]`, không cắt giữa từ) | ✅ Đạt |
| **Căn hàng `StatusBadge` (Mobile & Tablet `768px`)** | Lệch hàng (Backend/DB rớt xuống trái) | **Thẳng cột phải đồng nhất** trên cả 3 hàng (`<= 2px` sai số) | ✅ Đạt |
| **Chiều cao tiêu đề Accordion (Mobile / Tablet VI / Desktop)** | `146px` / `86px` (rớt dòng) / `55px` | **`102px` / `79px` (thẳng hàng) / `50px`** | ✅ Đạt |
| **Cắt tên endpoint trong `JsonPanel` (`360px` mở JSON)** | Cắt `GET /internal/system-ch...` (`172 > 160px`) | **Hiển thị đầy đủ 100%** (`clippedTexts = 0`) | ✅ Đạt |
| **Hiển thị trọn 1 màn hình khi JSON thu gọn** | Desktop (`569px`), Mobile không vừa | **Desktop (`565px <= 620px`) + Mobile `390×844` & `430×932` (`800px <= 844px`)** | ✅ Đạt |
| **Thông báo lỗi mất kết nối Backend (VI / JA)** | Hiện `Failed to fetch` thô; fallback Việt cứng trong `systemApi.js` | **VI:** `Không thể kết nối tới máy chủ Backend` · **JA:** `Backend サーバーに接続できません` · JSON lỗi chuẩn hóa `errorCode: "NETWORK_ERROR"` | ✅ Đạt |

---

## 3. Danh mục ảnh chụp đối chiếu local (Before vs After)

Các ảnh chụp PNG được tạo tự động khi chạy `npm run test:e2e` tại máy local (không đưa file ảnh nhị phân vào Git):

| Kích thước & Ngôn ngữ | Ảnh Before (local) | Ảnh After (local) |
|---|---|---|
| Mobile `360×800` (VI) | `before/screenshots/mobile-360x800-vi.png` | `after/screenshots/mobile-360x800-vi.png` |
| Mobile `360×800` (VI – JSON mở) | `before/screenshots/mobile-360x800-vi-json-open.png` | `after/screenshots/mobile-360x800-vi-json-open.png` |
| Mobile `360×800` (JA) | `before/screenshots/mobile-360x800-ja.png` | `after/screenshots/mobile-360x800-ja.png` |
| Mobile `390×844` (JA) | `before/screenshots/mobile-390x844-ja.png` | `after/screenshots/mobile-390x844-ja.png` |
| Mobile `430×932` (VI) | `before/screenshots/mobile-430x932-vi.png` | `after/screenshots/mobile-430x932-vi.png` |
| Tablet `768×1024` (VI) | `before/screenshots/tablet-768x1024-vi.png` | `after/screenshots/tablet-768x1024-vi.png` |
| Tablet `768×1024` (JA) | `before/screenshots/tablet-768x1024-ja.png` | `after/screenshots/tablet-768x1024-ja.png` |
| Desktop `1280×620` (VI) | `before/screenshots/desktop-1280x620-vi.png` | `after/screenshots/desktop-1280x620-vi.png` |
| Desktop `1366×650` (JA) | `before/screenshots/desktop-1366x650-ja.png` | `after/screenshots/desktop-1366x650-ja.png` |
| Desktop `1536×730` (VI) | `before/screenshots/desktop-1536x730-vi.png` | `after/screenshots/desktop-1536x730-vi.png` |
| Desktop `1920×1080` (VI) | `before/screenshots/desktop-1920x1080-vi.png` | `after/screenshots/desktop-1920x1080-vi.png` |
| Mock Backend Error `390×844` (JA / VI) | `before/screenshots/state-error-backend-390x844-ja.png` | `after/screenshots/state-error-backend-390x844-ja.png`, `state-error-backend-390x844-vi.png` |
| Mock DB Degraded `390×844` (VI / JA) | `before/screenshots/state-degraded-db-390x844-vi.png` | `after/screenshots/state-degraded-db-390x844-vi.png`, `state-degraded-db-390x844-ja.png` |
| Mock Loading `390×844` (JA / VI) | `before/screenshots/state-loading-390x844-ja.png` | `after/screenshots/state-loading-390x844-ja.png`, `state-loading-390x844-vi.png` |

*(Tổng cộng 30 ảnh trong `before/screenshots/` và 30 ảnh trong `after/screenshots/` trên máy local. Để tái tạo bộ ảnh `after/screenshots/` bất kỳ lúc nào, chạy `npm run test:e2e` trong `frontend/` khi PostgreSQL, Backend và Frontend đang hoạt động.)*
