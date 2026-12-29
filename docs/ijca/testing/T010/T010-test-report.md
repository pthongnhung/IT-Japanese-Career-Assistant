# T010 · Báo cáo Kiểm thử và Nghiệm thu Kỹ thuật (`FR-CV-003`)

- **Nhánh làm việc:** `feature/T010-cv-builder` (tách từ `develop` tại `c068f8c3f29f577326cc3892feecf02f0df5106d`)
- **Phạm vi:** `FR-CV-003`, `UC-008`, `API-019` (`POST /api/v1/cvs`), `AUX-009` (`GET /api/v1/cvs`), `AUX-026` (`GET /api/v1/catalog`), `BR-004`, `BR-007`, `BR-008`, `BR-016`, `TC-037`, `TC-038`, `I18N-04`.
- **Tổng hợp kiểm thử tự động trên mã cuối:** **`243/243` PASS** (`0` FAIL, `0` ERROR, `0` SKIPPED) + `npm run build` PASS (`2.21s`, không gộp vào tổng số bài test).

---

## 1. Bảng kết quả kiểm thử (phân biệt Thật / Mock / Demo / BLOCKED / CHƯA KIỂM)

| Hạng mục kiểm thử | Loại kiểm thử | Trạng thái | Số lượng | Bằng chứng |
|---|---|---|---:|---|
| Backend ArchUnit (`ModularMonolithArchitectureTest`) | Thật (Bytecode ArchUnit) | **PASS** | `7/7` | `mvnw.cmd clean verify` |
| Backend T010 Disabled-by-default (`CvApiDisabledByDefaultTest`) | Thật (Spring MockMvc + Testcontainers) | **PASS** | `1/1` | `POST/GET /api/v1/cvs`, `GET /api/v1/catalog` → `404` khi cờ mặc định `false` |
| Backend T010 Domain Unit (`CvContentAssemblerTest`) | Thật (JUnit 5 thuần miền) | **PASS** | `3/3` | `BR-007`, `BR-031`, `TC-023`, `TC-024`, Unicode code points |
| Backend T010 Integration (`CvApiIntegrationTest`) | Thật (PostgreSQL 16 Testcontainers + Flyway `V1–V6`) | **PASS** | `10/10` | `TC-037`, `TC-038`, `409 TEMPLATE_DEPRECATED`, `BR-007` + JSONB `{"text":"..."}`, `422 PROFILE_NO_CONFIRMED_FACTS`, `name` 1–100 Unicode, `401/403/404` (`BR-004`), `ownerId` `422`, Idempotency replay/`409`, `AUX-009`, `AUX-026`, OpenAPI |
| Backend hồi quy T001–T009 | Thật (PostgreSQL 16 Testcontainers) | **PASS** | `79/79` | Toàn bộ 100/100 Backend PASS (`BUILD SUCCESS`) |
| Playwright T010 Contract (`t010-api-contract.spec.js`) | HTTP Mock (Contract Harness) | **PASS** | `3/3` | Payload chuẩn `API-019` không `ownerId`, `TC-037` `parentId`, retry giữ nguyên `Idempotency-Key`, `TC-038` `422`, `409 TEMPLATE_DEPRECATED` không tự đổi mẫu, `409 IDEMPOTENCY_CONFLICT`, khóa chống gửi đúp |
| Playwright T010 UI/DEV Demo/IME/Responsive (`t010-ui-responsive.spec.js`) | DEV Demo (bộ nhớ) + Chromium CDP IME | **PASS** | `3/3` | 8 viewports × VI/JA (`0px` tràn ngang, `0` lỗi Console), bộ lọc font tĩnh chặt + `0` API nghiệp vụ + `0` rò rỉ dữ liệu CV qua URL/headers/Referer/body, `I18N-04` CDP IME (`scrollY = 12px` sai lệch `<= 2px`), banner động VI → JA → VI (`T010-L06`) |
| Production Build Preview `dist/` (`playwright.prod.config.js`) | Build `dist/` + Temp Backend đọc-chỉ `8082` (CORS `4173`) | **PASS** | `8/8` | T004C (`2`) + T005C (`1`) + T006 (`1`) + T007 (`1`) + T008 (`1`) + T009 (`1`) + **T010 (`1`)** xác nhận `/cvs?demo=1` tắt hoàn toàn trên `dist/` và `0` request `POST /api/v1/cvs` |
| Hồi quy Playwright T003B–T009 | E2E / Mock / DEV Demo | **PASS** | `129/129` | T003B+T004C (`45`), T005C (`23`), T006 (`14`), T007 (`18`), T008 (`15`), T009 (`14`) — khôi phục nguyên vẹn file metrics/JSON gốc |
| Build Production Frontend (`npm run build`) | Build check (không cộng vào test) | **PASS** | `1/1` | `dist/` built trong `2.21s` (giữ nguyên cảnh báo chunk `> 500 kB` từ T009) |
| Luồng đăng nhập JWT thật cho `/cvs` | Chặn phụ thuộc T029 | **BLOCKED** | — | `app.api.cvs.enabled=false` mặc định cho tới khi triển khai JWT Authentication **T029** |
| Chọn tập con dữ kiện từng dòng ngay trong `POST /api/v1/cvs` | Chênh lệch `SRS.md` vs `openapi.yaml` | **CHƯA ĐÁP ỨNG ĐẦY ĐỦ** | — | `API-019` (`additionalProperties: false`) chưa có `selectedFactIds`; xem mục 3 bên dưới |
| Kiểm thử cuộn sâu (`scrollY > 64px`), bộ gõ IME Windows thật & điện thoại vật lý | Ngoài phạm vi Chromium tự động | **CHƯA KIỂM** | — | `<header>` không sticky nên Playwright tự cuộn khi `scrollY > 64px`; cần kiểm thử thủ công trên thiết bị thật |

---

## 2. Lịch sử lỗi đã phát hiện và xử lý (`T010-L01` → `T010-L08`)

| Mã lỗi | Tệp | Trước khi sửa | Nguyên nhân | Sau khi sửa |
|---|---|---|---|---|
| `T010-L01` | `CvApiIntegrationTest.java` | `9/10` bài `ERROR` (`invalid input syntax for type json`) | Hàm seed test truyền chuỗi thường vào cột `profile_fact.value` kiểu `jsonb` thay vì `{"text":"..."}` chuẩn của `ProfileService`. | Chuẩn hóa 4 bản ghi seed sang `{"text":"..."}` theo đúng `ProfileService.parseGeneralFact`. |
| `T010-L02` | `t010-ui-responsive.spec.js` | `1/6` bài FAIL ở `forbiddenRequests` | Bộ lọc mạng đánh dấu 22 request `GET` Google Fonts hợp lệ từ `index.html` là request ngoài trái phép. | Phân loại riêng HTTPS `GET` stylesheet/font đúng hostname & họ font đã khai báo, đồng thời quét URL/query/headers/Referer/body và cấm `100%` `/api/...`. |
| `T010-L03` | `t010-ui-responsive.spec.js` | `2/6` bài FAIL (strict mode 2 nút `日本語`/`Tiếng Việt`) | Selector toàn trang trùng giữa nút `uiLang` trên `<header>` và nút `taskLang` trong form CV. | Giới hạn selector đổi `uiLang` trong `page.locator('header')` với accessible name chính xác và kiểm tra không làm đổi `taskLang`/`feedbackLang`. |
| `T010-L04` | `CvApiIntegrationTest.java` | Bài thứ 10 `ERROR` (`ijca-hikari-pool` cạn `10/10`) | Phương thức `assertConnectedToIsolatedTestContainer()` riêng gọi `dataSource.getConnection()` không đóng `Connection`. | Tái sử dụng `assertConnectedToIsolatedTestContainer(dataSource, jdbcTemplate)` của `PostgresContainerSupport` (`try-with-resources`), `0` rò rỉ kết nối. |
| `T010-L05` | `t010-ui-responsive.spec.js` | Bài 5 (`I18N-04`) FAIL | Kiểm tra đổi tiêu đề JA trước khi `compositionend` xảy ra, trái hành vi trì hoãn đúng chuẩn `I18N-04` của `PreferencesContext`. | Dùng Chromium CDP (`Input.imeSetComposition` + `Input.insertText`) xác minh trì hoãn trong composition và tự đổi JA sau `compositionend`. |
| `T010-L06` | `CvBuilderPage.jsx` | Banner thành công giữ chữ VI trên màn hình Mobile JA | Lưu chuỗi thông báo đã dịch sẵn trong state thay vì cấu trúc dữ liệu. | Lưu trạng thái có cấu trúc (`successNotice`, `errorState`), dịch động theo `uiLang`, giữ nguyên tên CV và bổ sung hồi quy VI → JA → VI. |
| `T010-L07` | `t010-ui-responsive.spec.js` | Bài 5 lệch `scrollY` (`120` → `0`) | Cuộn `120px` đẩy `<header>` (`64px`, không sticky) ra khỏi viewport khiến Playwright tự cuộn về `0` khi click nút ngôn ngữ. | Cuộn `12px` (`scrollY > 0`), xác minh nút Header nằm trọn trong viewport trước khi click, kiểm tra `scrollY` trước click / trong composition / sau `compositionend` lệch `<= 2px`. |
| `T010-L08` | `CvApiIntegrationTest.java` | Bài 10 FAIL lệch 1 khoảng trắng `{"text": "..."}` | PostgreSQL `jsonb::text` chuẩn hóa chèn 1 khoảng trắng sau `:`; test so chuỗi thô. | Parse JSON bằng `ObjectMapper.readTree(...)` trên cả API response và PostgreSQL `cv_version.content`, kiểm tra đúng 1 khóa `text`, kiểu chuỗi và nội dung nguyên vẹn không trim. |

**Lỗi còn tồn tại:** `0` lỗi tự động.

---

## 3. Phân tích yêu cầu chọn dữ kiện `FR-CV-003` và giới hạn hợp đồng `API-019`

- **Đối chiếu SRS & OpenAPI:** Luồng chính `FR-CV-003` nhắc *"chọn dữ kiện"*, nhưng `API-019` (`POST /api/v1/cvs`) trong `openapi.yaml` khóa `additionalProperties: false` với đúng 6 trường (`name`, `profileVersionId`, `templateId`, `taskLang`, `jdVersionId?`, `parentId?`) và **không có `selectedFactIds`**.
- **Mức độ đáp ứng hiện tại:** Đáp ứng chọn phiên bản hồ sơ nguồn (`profileVersionId`), xem trước dữ kiện đã xác nhận và lọc tuyệt đối dữ kiện chưa xác nhận (`BR-007`), dự án tách riêng kinh nghiệm (`TC-023`), loại chứng chỉ chờ kết quả (`TC-024`). **Chưa** hỗ trợ chọn/bỏ chọn từng dữ kiện riêng lẻ ngay tại `POST /api/v1/cvs`.
- **Ảnh hưởng & phương án:** Xem chi tiết phân tích 2 phương án mở rộng (dùng `API-020` ở T011 hoặc mở rộng có duyệt `selectedFactIds`) trong [T010-cv-builder.md](file:///d:/IT_Japanese_Career_Assistant/docs/api/T010-cv-builder.md).

---

## 4. Xác minh bảo toàn môi trường & `ijca_db` local

- `ijca-postgres` (`ijca_db`): giữ nguyên `11` bảng, Flyway `V1–V3` (tuyệt đối không áp dụng `V4`/`V5`/`V6` lên DB local).
- Tiến trình kiểm thử tạm cổng `8082`: đã dừng sạch (`Port8082Open=False`).
- Dịch vụ phát triển đang sẵn sàng: Backend `8081` (`200 OK`), Frontend `5173` (`200 OK`).
