# Báo cáo rà soát & nghiệm thu kỹ thuật T005D (Trước khi đưa lên Git)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Nhánh làm việc:** `feature/T005-career-target` (tách từ `develop` tại `e3c870f`, chưa stage/commit/push/merge)
- **Phạm vi T005D:** Làm rõ kết quả Production Preview & nguyên nhân CORS, đối chiếu đủ 4 mẫu Stitch A–D, xác minh lưu dữ liệu & lớp gọi API-011, chạy lại toàn bộ hồi quy trên mã cuối và rà soát danh sách file trước commit.

---

## 1. Phân tích & Xử lý Production Preview + CORS (Có bằng chứng thực tế)

### 1.1. Bằng chứng tái hiện trước khi xử lý
- **Bản build trước tinh chỉnh (`dist/assets/index-BdCVUvy-.js`):** chứa `VITE_API_BASE_URL = http://localhost:8081`.
- **Kiểm tra trực tiếp HTTP header trên Backend local cổng `8081`:**
  - `Origin: http://localhost:5173` → `/internal/system-check` và `/actuator/health` trả **`HTTP 200`**, `Access-Control-Allow-Origin: http://localhost:5173`.
  - `Origin: http://127.0.0.1:4173` (origin thực của Vite Preview) → `/internal/system-check` và `/actuator/health` trả **`HTTP 403`** (`Access-Control-Allow-Origin` trống).
- **Hai nguyên nhân độc lập đã xác minh:**
  1. **Lệch CORS origin giữa Preview (`http://127.0.0.1:4173`) và Backend local (`8081`, chỉ cho phép `http://localhost:5173`):** Khi chạy Preview nối tới Backend `8081`, trang `/` gặp `HTTP 403` CORS và dựng thêm cảnh báo kết nối `<div role="alert">Phát hiện sự cố kết nối...</div>`.
  2. **Selector quá rộng trong `frontend/tests/prod-preview/t004c-prod-preview.spec.js`:** Dòng 49 dùng `page.getByRole('alert')`, dẫn đến lỗi strict mode khi trang `/` đồng thời có 2 phần tử `role="alert"` (`language-load-error` và cảnh báo lỗi kết nối).

### 1.2. Xử lý tối thiểu trong phạm vi T005D (không đổi Backend/UI/`.env`)
1. Trong `frontend/tests/prod-preview/t004c-prod-preview.spec.js`: thu hẹp selector thành `page.getByTestId('language-load-error')` kết hợp xác minh `toHaveAttribute('role', 'alert')` (không dùng `.first()`, giữ nguyên mọi assertion) và bổ sung log kiểm tra request lỗi ngoài dự kiến (phân biệt với lệnh chặn chủ đích `**/assets/ja-*.js*`).
2. Trong `frontend/playwright.prod.config.js`: cho phép chỉ định đường dẫn báo cáo qua biến môi trường `PROD_PREVIEW_REPORT_FILE` để tách đầu ra T005D khỏi `docs/ijca/testing/T004C/`.
3. Khởi chạy một tiến trình Backend kiểm thử tách biệt trên cổng tạm **`8082`** với biến môi trường riêng của tiến trình (`SERVER_PORT=8082`, `CORS_ALLOWED_ORIGINS=http://127.0.0.1:4173`, `SPRING_PROFILES_ACTIVE=local` — không dùng wildcard `*`, không sửa `.env` hay dừng cổng `8081`), xác minh `HTTP 200` + `ACAO=http://127.0.0.1:4173`, build `dist/` với `VITE_API_BASE_URL=http://localhost:8082` và chạy **2 lượt liên tiếp không bật retry**.

### 1.3. Kết quả 2 lượt Production Preview liên tiếp trên cùng bản build cuối
- **Dấu nhận diện bản build cuối (`933ms`, 49 modules):**
  - `dist/assets/index-ALakBc_W.js` (`320,702 bytes`) — xác minh `http://127.0.0.1:4173/` phục vụ đúng `/assets/index-ALakBc_W.js`
  - `dist/assets/index-Bq3k1SZ5.css` (`24,235 bytes`)
  - `dist/assets/ja-B46ScLMY.js` (`9,494 bytes`)
- **Lượt 1 (`prod-preview-run1.json`):** **3/3 PASS** (`6.9s`, mã thoát `0`, `0` lỗi mạng ngoài dự kiến trên `/internal/system-check` & `/actuator/health`)
  - `t004c-prod-preview.spec.js` (Header quick switch chặn `ja-*.js` → giữ VI → Thử lại thành công): **PASS** (`1.7s`)
  - `t004c-prod-preview.spec.js` (Dialog preview chặn `ja-*.js` → giữ VI & bản nháp → Thử lại thành công): **PASS** (`1.4s`)
  - `t005c-prod-preview.spec.js` (`/onboarding/target?demo=1` trên `dist/` tắt hoàn toàn demo mode, đổi VI/JA bình thường, chặn lưu không xác thực không gửi `PUT`): **PASS** (`2.1s`)
- **Lượt 2 (`prod-preview-run2.json`, chạy liên tiếp trên cùng bản build, `retries: 0`):** **3/3 PASS** (`12.2s`, mã thoát `0`, `0` lỗi mạng ngoài dự kiến)
  - `t004c-prod-preview.spec.js` (Header quick switch): **PASS** (`1.1s`)
  - `t004c-prod-preview.spec.js` (Dialog preview): **PASS** (`7.6s`)
  - `t005c-prod-preview.spec.js` (Demo disabled on `dist/`): **PASS** (`1.5s`)
- Đã dừng sạch 2 tiến trình tạm (`8082` và `4173`) sau khi chạy xong; dịch vụ local gốc (`5173`, `8081`, PostgreSQL `5432`) vẫn hoạt động bình thường.

---

## 2. Kết quả kiểm thử trên mã cuối (Tách riêng theo từng cấu hình)

| Nhóm kiểm thử | Lệnh / Cấu hình | Số ca thu thập | PASS | FAIL | BLOCKED / CHƯA KIỂM | Đầu ra tách riêng |
|---|---|---:|---:|---:|---:|---|
| **Backend T001–T005A (ArchUnit + Flyway + Testcontainers PostgreSQL 16 + OpenAPI)** | `.\mvnw.cmd verify` | 48 | **48** | 0 | 0 | `backend/target/surefire-reports/` (`01:10 min`) |
| **Frontend Hồi quy T003B + T004C** | `npm run test:e2e` (`playwright.config.js`) | 45 *(19 T003B + 26 T004C)* | **45** | 0 | 0 | `docs/ijca/testing/T005D/dev-e2e-regression-results.json` *(báo cáo T003B/T004C giữ nguyên vẹn)* |
| **Frontend T005C UI, Responsive 8 viewport, IME & Contract Mock** | `npx playwright test --config=playwright.t005c.config.js` | 23 *(19 UI/Resp/IME + 4 Contract/Demo)* | **23** | 0 | 0 | `docs/ijca/testing/T005D/t005c-final-results.json` *(báo cáo T005C giữ nguyên vẹn)* |
| **Frontend Production Preview (`dist/`) — Lượt 1 & Lượt 2** | `playwright.prod.config.js` (chạy 2 lượt liên tiếp) | 3 × 2 lượt *(2 T004C + 1 T005C)* | **3/3** & **3/3** | 0 | 0 | `prod-preview-run1.json`, `prod-preview-run2.json` |
| **Stitch MCP xác minh mẫu D** | `get_screen` (`e6c404df7e864db0a7231c200ac14e7b`) | 1 | **1** | 0 | 0 | Đọc thành công `780 × 1794` (`MOBILE`) |
| **`TC-021` toàn luồng** *(lưu thật với tài khoản đã xác minh → mở bước chọn dữ liệu AI)* | Phụ thuộc T029 + `FR-DATA-001` | 1 | 0 | 0 | **BLOCKED** | Không đánh dấu PASS từ mock HTTP `200` |
| **`TC-022` toàn luồng** *(yêu cầu cá nhân hóa thiếu vị trí → 422 và không gọi AI)* | Phụ thuộc luồng gọi AI + T029 | 1 | 0 | 0 | **BLOCKED** | Không đánh dấu PASS chỉ từ validation frontend |
| **Điểm chuyển bỏ qua → nhập hồ sơ thủ công** | Phụ thuộc `T006` | 1 | 0 | 0 | **BLOCKED** | Đã có callback `onSkipToManualProfile` & thông báo giới hạn |
| **Kiểm thử thủ công trên điện thoại thật & Microsoft Japanese IME (Windows)** | Thủ công trên thiết bị thật | 1 | 0 | 0 | **CHƯA KIỂM** | Playwright chỉ dùng giả lập Chromium & CDP IME |

---

## 3. Rà soát vệ sinh Git & Đề xuất phân nhóm commit (Chưa stage / commit)

- `git diff --check`: **PASS** (`EXIT=0`).
- `git diff --cached --stat`: **rỗng** (chưa thay đổi Git index).
- Quét secret trong diff & tài liệu: **`0` kết quả khớp**.
- Quét đường dẫn máy cá nhân: phát hiện 1 dòng đường dẫn tuyệt đối ổ đĩa máy cục bộ (`backend`) trong `docs/api/T005-career-target.md` và đã đổi sang đường dẫn tương đối `cd backend`. Lưu ý các file Playwright JSON (`playwright-*.json`, `dev-e2e-regression-results.json`, `t005c-final-results.json`, `prod-preview-run*.json`) có chứa `rootDir` tuyệt đối của máy phát triển nên khuyến nghị **giữ local** cùng thư mục ảnh `screenshots/`.

### Đề xuất phân nhóm file (khi bạn duyệt đưa lên Git)

1. **Nhóm T005A (Backend API-011 + Shared Idempotency/Precondition + Testcontainers + Docs):**
   - Sửa: `README.md`, `backend/src/main/resources/application.yml`, `backend/src/main/java/com/ijca/modules/career/domain/CareerTarget.java`, `backend/src/main/java/com/ijca/modules/career/infrastructure/CareerTargetRepository.java`, `backend/src/main/java/com/ijca/modules/identity/api/AccountIdentityView.java`, `backend/src/main/java/com/ijca/modules/identity/application/PreferenceService.java`
   - Mới: `backend/src/main/java/com/ijca/shared/api/{IdempotencyHeaderSupport,VersionPrecondition}.java`, `backend/src/main/java/com/ijca/modules/identity/api/{IdempotencyPort,IdempotencyStoreCommand,StoredIdempotencyResponse}.java`, `backend/src/main/java/com/ijca/modules/identity/application/IdempotencyService.java`, `backend/src/main/java/com/ijca/modules/career/domain/{CareerRoleCatalog,CareerTargetValidationRules}.java`, `backend/src/main/java/com/ijca/modules/career/api/{ActiveCareerTargetView,CareerTargetController,CareerTargetPersonalizationGate,CareerTargetResponse,CareerTargetResult,CareerTargetUseCase,UpdateCareerTargetRequest}.java`, `backend/src/main/java/com/ijca/modules/career/application/CareerTargetService.java`, `backend/src/test/java/com/ijca/modules/career/{CareerTargetApiDisabledByDefaultTest,CareerTargetApiIntegrationTest}.java`, `docs/api/T005-career-target.md`, `docs/testing/T005A-backend-test-report.md`
2. **Nhóm T005B (Tài liệu thiết kế Google Stitch):**
   - `docs/ijca/stitch/DESIGN.md`, `docs/ijca/stitch/T005-UI.md`, `docs/ijca/stitch/T005B-career-target-preview.md`
3. **Nhóm T005C (Frontend React `/onboarding/target`, API client, i18n, Playwright):**
   - Sửa: `frontend/src/App.jsx`, `frontend/src/i18n/bundles/vi.js`, `frontend/src/i18n/bundles/ja.js`
   - Mới: `frontend/src/constants/careerTarget.js`, `frontend/src/services/careerTargetApi.js`, `frontend/src/components/{RoleCombobox,CareerTargetPage}.jsx`, `frontend/playwright.t005c.config.js`, `frontend/tests/t005c/{t005c-ui-responsive,t005c-api-contract}.spec.js`, `frontend/tests/prod-preview/t005c-prod-preview.spec.js`, `frontend/tests/e2e/fixtures/t005c-contract-harness.{html,jsx}`, `docs/ijca/testing/T005C/T005C-test-report.md`, `docs/ijca/testing/T005C/metrics.json`
4. **Nhóm T005D (Hiệu chỉnh kiểm thử Production Preview & Báo cáo nghiệm thu kỹ thuật):**
   - `frontend/playwright.prod.config.js`, `frontend/tests/prod-preview/t004c-prod-preview.spec.js`, `docs/ijca/testing/T005D/T005D-technical-acceptance-report.md`
5. **Nên giữ local (KHÔNG commit lên Git — bổ sung `.git/info/exclude` trước khi commit):**
   - `docs/ijca/testing/T005C/screenshots/*.png` (ảnh chụp dung lượng lớn)
   - `docs/ijca/testing/T005C/playwright-results.json`, `docs/ijca/testing/T005C/playwright-prod-results.json`
   - `docs/ijca/testing/T005D/{prod-preview-run1,prod-preview-run2,dev-e2e-regression-results,t005c-final-results}.json` (chứa đường dẫn tuyệt đối `rootDir` máy cá nhân & dữ liệu chạy thô)
   - `.env`, `frontend/dist/`, `frontend/node_modules/`, `backend/target/` (đã nằm trong `.gitignore`).
