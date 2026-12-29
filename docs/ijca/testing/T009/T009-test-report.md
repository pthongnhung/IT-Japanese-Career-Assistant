# Báo cáo kiểm thử & Nhật ký lỗi T009 – Đối chiếu năng lực theo bằng chứng (`API-026`, `FR-JD-002`, `UC-010`, `BR-007`, `BR-014`, `BR-033`, `TC-051`, `TC-052`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Nhánh làm việc:** `feature/T009-jd-matching` (tách từ `develop` tại `18e04777350d5ef70502429f026ea20d9c20bbfc`)
- **Tham chiếu Stitch:** Desktop VI `73c1cff8010b40828c844279171e0c61` · Mobile JA `a48f946d44494c81ab2e45b166466e76` (Project `7417728964813785770`, Design System `assets/14990303654192124401`)
- **Dữ liệu đo & bằng chứng cục bộ:** [`metrics.json`](metrics.json) · `playwright-results.json`, `playwright-prod-results.json`, `reg-t003b-t004c-results.json`, `reg-t005c-results.json`, `reg-t006-results.json`, `reg-t007-results.json`, `reg-t008-results.json`, `screenshots/`, `stitch-ref/` *(7 JSON thô & 6 ảnh chụp lưu cục bộ, không đưa lên Git)* · 20 tệp `backend/target/surefire-reports/TEST-*.xml`

---

## 1. Nhật ký lỗi đã phát hiện, xin duyệt và kiểm thử lại (`T009-L01` – `T009-L03`)

*(Lưu giữ đầy đủ kết quả FAIL lượt đầu trước khi sửa và kết quả PASS sau khi được duyệt.)*

| Mã | Mô tả ngắn & Mức ảnh hưởng | Kết quả trước sửa | Phương án đã duyệt | Kết quả sau sửa |
|---|---|---|---|---|
| **T009-L01** | `com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine` nhập trực tiếp các DTO từ `com.ijca.modules.career.api.*`, vi phạm quy tắc ArchUnit `domainLayerShouldNotDependOnApiApplicationOrInfrastructure` *(Trung bình — chặn Maven `verify`)* | **FAIL** (`85/86` trên `.\mvnw.cmd clean verify`; `6/7` ArchUnit) | Tách các record đầu vào thuần domain ngay trong `JdEvidenceMatchingEngine.java`, chuyển ánh xạ `career.api` → domain về tầng `application` (`JobDescriptionService.java`) và cập nhật `JdEvidenceMatchingEngineTest.java`. Không sửa ArchUnit hay quy tắc tính điểm. | **PASS (`86/86`, gồm `7/7` ArchUnit)** |
| **T009-L02** | Test Playwright T009 gọi `getByTestId('quick-lang-ja')` / `quick-lang-vi` không tồn tại trong `Header.jsx` *(Thấp — chỉ ở file test T009)* | **FAIL (Timeout)** ở `t009-api-contract.spec.js` và `t009-ui-responsive.spec.js` | Đổi selector trong 2 file test sang `getByRole('button', { name: '日本語' })` và `getByRole('button', { name: 'Tiếng Việt' })`, đồng nhất T008. Không sửa `Header.jsx`. | **PASS (`14/14` Playwright T009)** |
| **T009-L03** | Dữ liệu mẫu giả `SAMPLE_JD_T009_TC051` viết `"SQLのSELECTとJOINを使った開発経験があると歓迎します。"` bị regex tách câu ghép `COMPOUND_JP_AND` của T007 cắt đôi ở chữ `と` trước `経験` thành 2 dòng `PREFERRED` riêng (`3,0 / 4 = 75,0%` thay vì `2,5 / 3 = 83,3%`) *(Trung bình — sai dữ liệu mẫu demo `TC-051`)* | **FAIL** (`75,0%` thay vì `83,3%` trên `t009-ui-responsive.spec.js`) | Chỉ đổi câu mẫu `SAMPLE_JD_T009_TC051` trong `jdMatching.js` sang `"SQL（SELECT / JOIN）を使ったクエリ作成を歓迎します。"` và đồng bộ `SQL_QUOTE` trong `t009-api-contract.spec.js`. Giữ nguyên bộ trích xuất T007 và ghi nhận hạn chế của T007 bên dưới. | **PASS (`2,5 / 3 = 83.3333%` → `83,3%` VI / `83.3%` JA; `14/14` Playwright T009)** |

Không phát sinh lỗi mới (`T009-L04`) nào trong toàn bộ lượt kiểm thử lại.

---

## 2. Hạn chế đã phát hiện của bộ trích xuất tiếng Nhật T007 (Giữ nguyên T007, ghi nhận để cải tiến sau)

- **Câu đầu vào tái hiện:** `"SQLのSELECTとJOINを使った開発経験があると歓迎します。"`
- **Nguyên nhân:** Regex `COMPOUND_JP_AND` trong `LocalSimulatedJdExtractor.java` và `frontend/src/constants/jobDescription.js` tách câu ghép tại trợ từ `と` bất kỳ khi phía sau câu có chứa từ khóa `経験` (hoặc tên công nghệ/chứng chỉ). Trong câu trên, `SELECT` và `JOIN` là hai mệnh đề con của cùng một kỹ năng `SQL`, nhưng do cuối câu có cụm `開発経験` nên bộ trích xuất cắt thành 2 dòng `PREFERRED` tách rời (`"SQLのSELECT"` và `"JOINを使った開発経験があると歓迎します"`).
- **Ảnh hưởng với JD thực tế:** Khi người dùng dán JD tiếng Nhật liệt kê các khái niệm con nối bằng `と` rồi kết thúc bằng `開発経験` / `経験`, bước trích xuất nháp T007 có thể tách quá nhỏ một tiêu chí thành 2 dòng; người dùng vẫn có thể chỉnh/gộp ở bước duyệt từng dòng T008 trước khi chốt và đối chiếu T009.
- **Đề xuất xử lý sau (chưa tự ý sửa T007 ở lượt này):** Mở một phiếu bảo trì nhỏ cho T007 (hoặc khi nâng cấp bộ trích xuất AI thật) để tránh tách ở `と` khi vế trước/sau là từ khóa con cùng một kỹ năng (`SELECTとJOIN`, `HTMLとCSS`, `設計と実装`...), kèm bộ kiểm thử hồi quy song song Backend + Frontend.

---

## 3. Bằng chứng `TC-051` và `TC-052`

- **`TC-051` (dữ liệu giả độc lập, không sửa seed T007):**
  - Bộ yêu cầu trích xuất từ `SAMPLE_JD_T009_TC051` (70 ký tự):
    1. `MUST` (trọng số `2`): `"Javaの基礎知識は必須です"` (`startOffset = 7, endOffset = 21`, khớp nguyên văn 100%) → hồ sơ xác nhận `SKILL: Java` → **`MET` (`1,0`)**.
    2. `PREFERRED` (trọng số `1`): `"SQL（SELECT / JOIN）を使ったクエリ作成を歓迎します"` (`startOffset = 35, endOffset = 68`, khớp nguyên văn 100%) → hồ sơ xác nhận `SKILL: SQL (SELECT cơ bản)` (thiếu `JOIN`) → **`PARTIAL` (`0,5`)**, `matchedPart = "SELECT"`, `missingPart = "JOIN"`.
    3. `UNCLEAR` (trọng số `0`): mức tiếng Nhật chưa nêu rõ (`quote = ""`, `startOffset = null`, `endOffset = null`) → loại khỏi cả tử và mẫu.
  - **Kết quả tính toán xác minh:** `numerator = 2.5000`, `denominator = 3.0000`, `score = 83.3333` → giao diện làm tròn 1 chữ số thập phân hiển thị **`83,3%`** (VI) và **`83.3%`** (JA). Thêm mục `UNCLEAR` vào `TC-051` không làm thay đổi tỷ lệ.
- **`TC-052` & biên điểm `0%`:**
  - Chỉ có `UNCLEAR` hoặc danh sách yêu cầu rỗng (`0` mục) → `numerator = 0`, `denominator = 0`, `score = null`, `insufficientData = true`, giao diện hiển thị **`N/A`** (không hiển thị `%` / không hiển thị `0%`) kèm lý do và câu hỏi xác minh.
  - Yêu cầu rõ ràng (`MUST`/`PREFERRED`) nhưng hoàn toàn thiếu bằng chứng → `score = 0.0000` (`0,0%` VI / `0.0%` JA).

---

## 4. Tổng hợp kết quả kiểm thử & build (Lượt cuối — đối chiếu trực tiếp 20 XML + 7 JSON)

> `npm run build` là bước kiểm tra build sản phẩm (không cộng vào tổng **222** bài kiểm thử tự động).

| Hạng mục | Môi trường / Nguồn bằng chứng trên đĩa | Kết quả | Trạng thái |
|---|---|---:|---|
| **Backend (`.\mvnw.cmd clean verify`)** | PostgreSQL 16 thật (Testcontainers `ijca_test_clean`) + Flyway `V1–V5` + ArchUnit `7/7` + OpenAPI 3.1 · 20 tệp `backend/target/surefire-reports/TEST-*.xml` | **86/86** (`01:17`) | **PASS** |
| **Frontend T009 (`playwright.t009.config.js`)** | Chromium DEV Demo (`?demo=1`) + HTTP Mock `API-026` · `docs/ijca/testing/T009/playwright-results.json` (`expected=14, unexpected=0`) | **14/14** (`1.4m`) | **PASS** |
| **Production Preview `dist/` (`playwright.prod.config.js`)** | Build `dist/` nối Backend tạm chỉ-đọc `8082` (`SPRING_FLYWAY_ENABLED=false`, `ACAO=http://127.0.0.1:4173`) · `docs/ijca/testing/T009/playwright-prod-results.json` (`expected=7, unexpected=0`) | **7/7** (`25.7s`) | **PASS** |
| **Hồi quy T003B + T004C (`npm run test:e2e`)** | Chromium · `docs/ijca/testing/T009/reg-t003b-t004c-results.json` (`expected=45, unexpected=0`) | **45/45** | **PASS** |
| **Hồi quy T005C (`playwright.t005c.config.js`)** | Chromium · `docs/ijca/testing/T009/reg-t005c-results.json` (`expected=23, unexpected=0`) | **23/23** | **PASS** |
| **Hồi quy T006 (`playwright.t006.config.js`)** | Chromium · `docs/ijca/testing/T009/reg-t006-results.json` (`expected=14, unexpected=0`) | **14/14** | **PASS** |
| **Hồi quy T007 (`playwright.t007.config.js`)** | Chromium · `docs/ijca/testing/T009/reg-t007-results.json` (`expected=18, unexpected=0`) | **18/18** (`1.2m`) | **PASS** |
| **Hồi quy T008 (`playwright.t008.config.js`)** | Chromium · `docs/ijca/testing/T009/reg-t008-results.json` (`expected=15, unexpected=0`) | **15/15** (`1.4m`) | **PASS** |
| **Tổng test tự động đã xác minh** | `86 Backend + 136 Playwright` (20 XML + 7 JSON) | **222/222** | **PASS** |
| **Frontend Production Build (`npm run build`)** | Build thật (`vite build`, 57 modules, `dist/assets/ja-CdAydWve.js 30.08 kB`) — *không tính vào số test* | `4.75s` / `3.32s` | **PASS** |
| **Luồng E2E thật (JWT + `FR-DATA-001` + `ai_job` dùng chung)** | `app.api.job-descriptions.enabled=false` mặc định trước T029; `DefaultJdContentPermissionPort` fail-closed (`403`) | — | **BLOCKED** |
| **Thử tay trên điện thoại thật & bộ gõ tiếng Nhật Windows thực tế** | Chưa kiểm thủ công trên thiết bị thật | — | **CHƯA KIỂM** |

---

## 5. Thống kê chính xác tệp T009 theo Git (`38 tệp` dự kiến commit)

- **Backend & Migration — 21 tệp** (`4 M + 17 ??`):
  - Sửa (`4 M`): `JobDescriptionController.java`, `JobDescriptionUseCase.java`, `JobDescriptionService.java`, `JobDescriptionApiDisabledByDefaultTest.java`
  - Migration mới (`1 ??`): `backend/src/main/resources/db/migration/V5__add_match_result_tables.sql`
  - Cổng đọc `career.api` & triển khai (`4 ??`): `CareerMatchEvidencePort.java`, `CareerTargetSnapshot.java`, `ProfileMatchSnapshot.java`, `CareerMatchEvidenceQueryService.java`
  - `opportunities` mới (`12 ??`): `CreateJdMatchRequest.java`, `CreateJdMatchResponse.java`, `MatchEvidenceView.java`, `MatchResultItemView.java`, `JdEvidenceMatchingEngine.java`, `JdMatchStatus.java`, `MatchResult.java`, `MatchResultItem.java`, `MatchResultRepository.java`, `MatchResultItemRepository.java`, `JdMatchApiIntegrationTest.java`, `JdEvidenceMatchingEngineTest.java`
- **Frontend & Playwright — 11 tệp** (`5 M + 6 ??`):
  - Sửa (`5 M`): `JobDescriptionPage.jsx`, `jobDescriptionApi.js`, `vi.js`, `ja.js`, `t007-contract-harness.jsx`
  - Thêm mới (`6 ??`): `JdMatchPanel.jsx`, `jdMatching.js`, `playwright.t009.config.js`, `t009-ui-responsive.spec.js`, `t009-api-contract.spec.js`, `t009-prod-preview.spec.js`
- **Tài liệu & Báo cáo T009 — 6 tệp** (`2 M + 4 ??`):
  - Sửa (`2 M`): `README.md`, `docs/ijca/stitch/DESIGN.md`
  - Thêm mới (`4 ??`): `docs/api/T009-jd-matching.md`, `docs/ijca/stitch/T009-UI.md`, `docs/ijca/testing/T009/T009-test-report.md`, `docs/ijca/testing/T009/metrics.json`
- **Tệp T009 giữ cục bộ, không đưa lên Git (`13 ??`):** `7` JSON thô (`playwright-results.json`, `playwright-prod-results.json`, `reg-t003b-t004c-results.json`, `reg-t005c-results.json`, `reg-t006-results.json`, `reg-t007-results.json`, `reg-t008-results.json`), `4` ảnh React trong `docs/ijca/testing/T009/screenshots/` và `2` ảnh Stitch trong `docs/ijca/testing/T009/stitch-ref/`.

---

## 6. Bảo toàn môi trường cục bộ

- **PostgreSQL cục bộ (`ijca_db`):** `flyway_schema_history` vẫn dừng tại `V1`, `V2`, `V3` (`3` dòng), `table_count = 11` (chưa chạy `V5` lên `ijca_db`, dữ liệu cục bộ nguyên vẹn).
- **Cổng tạm `8082`:** Đã tắt hoàn toàn (`Port8082Open=False`).
- **Dịch vụ cục bộ đang chạy:** Backend `http://localhost:8081/actuator/health` (`200 OK`), Frontend `http://localhost:5173` (`200 OK`).
- **Trạng thái Git:** Nhánh `feature/T009-jd-matching`, `0` tệp staged, chưa commit/push/merge; toàn bộ tệp cục bộ T004C–T008 giữ nguyên.
