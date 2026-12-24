# Báo cáo nghiệm thu Frontend T004C – Ngôn ngữ và Múi giờ (React + Playwright)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Nhánh làm việc:** `feature/T004-preferences` (sau commit Backend T004A `19d3ac6`)
- **Phạm vi:** Triển khai giao diện cài đặt 4 tùy chọn ngôn ngữ & múi giờ độc lập (`uiLang`, `taskLang`, `feedbackLang`, `zone`), kiến trúc nạp gói bản dịch tách chunk, lưu trữ khách `localStorage`, API client sẵn sàng cho T029 và kiểm thử Playwright trên cả môi trường Development và Production Build (`dist/`). **Không sửa Backend, không sửa Database, không tự bật feature flag Backend.**
- **Google Stitch Project:** `IT Japanese Career Assistant` (`7417728964813785770`)
- **Design System (giữ nguyên):** `IJCA Pine Teal & Warm Stone Minimalist Design System` (`assets/14990303654192124401`)
- **Screen ID Stitch thực tế đã tinh chỉnh & sử dụng:**
  - Desktop (Tiếng Việt): `34fe4e439a0a44239c4d07aa5dbc800c` (`T004-Preferences-Desktop-VI` — đã tinh chỉnh thêm dấu check `#285C57` và rút gọn mô tả thành `"Chọn ngôn ngữ và múi giờ bạn muốn dùng."`)
  - Mobile (Tiếng Nhật): `76172f7e1d834171b1a0b4c10211cbd0` (`T004-Preferences-Mobile-JA` — đã tinh chỉnh thêm dấu check `#285C57` cho 3 nhóm ngôn ngữ)
- **Dữ liệu kiểm thử:** [`metrics.json`](metrics.json) · [`playwright-results.json`](playwright-results.json) · [`playwright-prod-results.json`](playwright-prod-results.json)

---

## 1. Kết quả Production Build (`npm run build`) & Kiểm thử trên bản `dist/` (Vite Preview)

### 1.1. Kết quả `npm run build`
- **Lệnh chạy:** `npm run build` tại `frontend/`
- **Kết quả:** **PASS** (`vite build` hoàn tất trong `1.05s`, 45 modules)
- **Bundle đầu ra (xác nhận tách chunk động cho gói tiếng Nhật & không đóng gói test fixture vào `dist/`):**
  - `dist/index.html` (`0.89 kB` | gzip `0.52 kB`)
  - `dist/assets/index-CvmITDUw.css` (`21.46 kB` | gzip `5.13 kB`)
  - `dist/assets/index-D5lUcoF3.js` (`274.72 kB` | gzip `83.26 kB`)
  - `dist/assets/ja-D0gl-agY.js` (`4.05 kB` | gzip `1.83 kB` — chunk thực tế nạp động cho bản dịch `ja`)

### 1.2. Kết quả kiểm thử Production Build thực tế (`vite preview` phục vụ `dist/` trên cổng `4173`)
- **Bộ kiểm thử:** `frontend/tests/prod-preview/t004c-prod-preview.spec.js` (`playwright.prod.config.js`)
- **Kết quả:** **2/2 PASS** (`11.4s`, `0 failed`, `0 skipped`)

| Kịch bản trên bản Production `dist/` | Kết quả | Bằng chứng kiểm thử |
|---|---|---|
| **Chuyển ngôn ngữ nhanh (Header) khi chặn chunk thật `dist/assets/ja-*.js`** | **PASS** | Chặn `**/assets/ja-*.js` bằng `route.abort('failed')` → giữ nguyên giao diện VI (`lang="vi"`), hiển thị cảnh báo lỗi kèm nút `Thử lại`, không ghi đè `localStorage`; mở mạng & bấm `Thử lại` → chuyển sang `接続確認` (`lang="ja"`) thành công **không reload trang** (dấu phiên `window.__ijcaProdSessionToken` giữ nguyên). |
| **Xem trước ngôn ngữ trong Hộp thoại Cài đặt khi chặn chunk thật `dist/assets/ja-*.js`** | **PASS** | Sửa bản nháp (`taskLang=vi`, `zone=Asia/Tokyo`), chặn `**/assets/ja-*.js` khi xem trước `JA` → giữ giao diện VI, bảo toàn toàn bộ bản nháp, không ghi đè `localStorage`; mở mạng & bấm `Thử lại` → chuyển sang `言語とタイムゾーン` (`lang="ja"`) thành công **không reload trang** và vẫn giữ nguyên bản nháp `taskLang=vi`, `zone=Asia/Tokyo`. |

---

## 2. Kết quả kiểm thử Development E2E (`npm run test:e2e`) & Hồi quy Backend

### 2.1. Hồi quy Backend (`.\mvnw.cmd verify`)
- **Kết quả:** **36/36 PASS** (`0 Failures`, `0 Errors`, `0 Skipped`, `BUILD SUCCESS` trong `01:21 min`), bao gồm ArchUnit, Flyway trên Testcontainers PostgreSQL 16, OpenAPI và toàn bộ integration test T001–T004A.

### 2.2. Kiểm thử Playwright Development (`npm run test:e2e`)
- **Môi trường:** Chromium độc lập nối trực tiếp Frontend Vite Dev (`5173`), Backend Spring Boot (`8081`) và PostgreSQL (`5432`)
- **Tổng thời gian:** `1.6 phút` (**45 passed**, `0 failed`, `0 skipped`, `0 flaky`)

| Bộ kiểm thử | Tổng | PASS | FAIL | BLOCKED | NOT RUN | Ghi chú |
|---|---:|---:|---:|---:|---:|---|
| **Hồi quy T003B (`t003b-responsive.spec.js`)** | 19 | **19** | 0 | 0 | 0 | Giữ nguyên 100% assertion 19 test cũ (8 kích thước × VI/JA + 3 mock trạng thái mạng) |
| **T004C Responsive Matrix (`t004c-preferences.spec.js` — 8 kích thước × VI/JA)** | 16 | **16** | 0 | 0 | 0 | Desktop Modal (`470–520px`), Mobile Bottom Sheet (`>= 44px`), dấu check 3 nhóm ngôn ngữ, Escape + focus, `0` tràn ngang, `0` cắt chữ, `0` Console error, `0` gọi trái phép `/api/v1/me/preferences` |
| **T004C Nghiệp vụ, Lưu trữ, Múi giờ, Offline, TC-019, TC-020, API 412, Edge cases & I18N-04 IME** | 10 | **10** | 0 | 0 | 0 | Gồm 6 kịch bản cốt lõi + 3 edge-case + 1 kịch bản IME mid-composition `I18N-04` qua Chromium CDP (`Input.imeSetComposition` + `Input.insertText`) |
| **T004C Production Build `dist/` (`t004c-prod-preview.spec.js`)** | 2 | **2** | 0 | 0 | 0 | Chạy độc lập trên `vite preview` (`127.0.0.1:4173`) phục vụ thư mục `dist/` |
| **Tích hợp thật `GET/PUT /api/v1/me/preferences` với AccessJWT thực tế** | 1 | 0 | 0 | **1** | 0 | **BLOCKED (chờ T029 JWT Authentication):** Backend tắt cờ mặc định `app.api.preferences.enabled=false` và chưa có đăng nhập; đã kiểm thử độc lập ở Backend T004A và mock HTTP ở Frontend T004C |

---

## 3. Chi tiết kết quả từng kịch bản T004C (bao gồm TC-019, TC-020 & Edge cases)

| Mã / Kịch bản | Môi trường | Trạng thái | Bằng chứng kiểm thử |
|---|---|---|---|
| **Responsive Modal & Bottom Sheet** (8 kích thước × VI/JA) | Development (thật) | **PASS** (16/16) | `docScrollWidth <= docClientWidth`, `overflow-x !== hidden`, `clippedTexts = []`, `checkedWithIconCount = 3`, nút Lưu & Hủy trong viewport |
| **Lưu 4 trường độc lập, Refresh khôi phục, Hủy hoàn tác & Khôi phục `localStorage` hỏng** | Development (thật) | **PASS** | `localStorage` chỉ lưu 4 trường (`uiLang`, `taskLang`, `feedbackLang`, `zone`); `{broken-json` tự khôi phục mặc định; Hủy hoàn tác về VI & trả focus về nút bánh răng |
| **Tìm kiếm múi giờ IANA & Đổi múi giờ giữ nguyên UTC gốc** | Development (mock `timestampUtc` + UI thật) | **PASS** | Đổi `Asia/Ho_Chi_Minh` → `Asia/Tokyo` dịch hiển thị `+2h` trong khi JSON gốc vẫn giữ `2026-12-16T05:00:00.000Z` |
| **Đổi ngôn ngữ ngoại tuyến sau khi đã tải gói dịch** | Development (`setOffline(true)`) | **PASS** | Chuyển đổi `VI ↔ JA` mượt mà từ bộ nhớ đệm kèm thông báo ngoại tuyến |
| **`TC-019`** *(Đổi UI VI → JA giữ câu trả lời Nhật, vùng chọn, scroll, IME & `feedbackLang=VI`)* | Development (logic thật + test fixture `t004c-harness.html`) | **PASS** | Giữ nguyên văn bản Nhật, selection `(11, 21)`, `scrollTop=140`, IME `compositionstart/end`, `feedbackLang=vi`, `taskLang=ja`, không reload |
| **`TC-020` (Development)** *(Chặn `**/i18n/bundles/ja*` trên dev)* | Development (logic thật + chặn mạng) | **PASS** | Giữ VI + bản nháp + không ghi đè `localStorage`; mở mạng & bấm `Thử lại` nạp `ja` thành công |
| **`TC-020` (Production Build `dist/`)** *(Chặn `**/assets/ja-*.js` trên `vite preview`)* | Production `dist/` (`127.0.0.1:4173`) | **PASS** (2/2) | Đã xác minh trên cả Header Quick Switch và Settings Dialog Draft; `Thử lại` chuyển sang `ja` không reload trang |
| **API Client hợp đồng T004A (`ETag`, `Idempotency-Key`, `412`, `If-None-Match: *`, Opt-in Sync)** | Development (`preferencesApi.js` thật + mock HTTP) | **PASS** | Đúng tên trường `uiLang`, `taskLang`, `feedbackLang`, `zone`; kiểm chứng `If-Match`, `If-None-Match: *`, `412` giữ bản nháp, tải bản mới nhất, opt-in sync |
| **Chuyển đổi ngôn ngữ liên tục (`VI → JA trễ → VI`)** | Development (chặn trễ `ja.js`) | **PASS** | Bộ đếm tuần tự `languageSwitchSeqRef` ngăn gói `JA` về trễ ghi đè lựa chọn `VI` mới hơn |
| **Hủy hộp thoại khi gói dịch đang tải** | Development (chặn trễ `ja.js`) | **PASS** | Đóng hộp thoại tức thì; khi gói `JA` về trễ không đổi UI và không ghi đè `localStorage` |
| **`localStorage` bị từ chối quyền ghi / `QuotaExceededError`** | Development (giả lập `QuotaExceededError`) | **PASS** | Không sập trang (`pageErrors = []`); chuyển nhanh trên Header vẫn hoạt động trên bộ nhớ (không báo nhầm lỗi tải gói); hộp thoại hiển thị `"Không thể lưu tùy chọn"` và giữ nguyên bản nháp |
| **`I18N-04` IME mid-composition (`よやく` → đổi UI → `予約`)** | Development (Chromium CDP `Input.imeSetComposition` + `Input.insertText`) | **PASS** | Khi đang ghép `よやく`, bấm nút `日本語` trên Header không đánh mất focus (`onMouseDown` preventDefault) và trì hoãn dựng lại nhãn đến sau `compositionend`; khi chốt `予約` nội dung đúng `Spring Bootで予約` (không mất/nhân đôi), giữ focus, con trỏ, `scrollTop=140`, không reload và giữ nguyên `taskLang`, `feedbackLang`, `zone`. *(Lưu ý: đây là kiểm thử tự động qua giao thức IME của Chromium CDP; kiểm thử thủ công bằng bộ gõ Microsoft Japanese IME trên Windows vẫn do người dùng xác minh trực tiếp nếu cần.)* |

---

## 4. Ghi chú về ảnh chụp kiểm thử cục bộ

Các ảnh chụp màn hình PNG đối chiếu giao diện thực tế (Desktop `1366×650`, Tablet `768×1024`, Mobile `390×844` và `360×800` ở cả VI và JA) được lưu cục bộ tại `docs/ijca/testing/T004C/screenshots/` trên máy phát triển và loại trừ khỏi Git theo quy ước không commit ảnh dung lượng lớn.
