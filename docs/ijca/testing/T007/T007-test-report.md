# Báo cáo kiểm thử & Nhật ký lỗi T007 – Lưu nguyên văn JD & Trích xuất yêu cầu nháp (`FR-JD-001`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Nhánh làm việc:** `feature/T007-jd-extraction` (tách từ `develop` tại `35c7191475f039eb0517b9453fd19a2d58fc75a2`)
- **Tham chiếu Stitch:** Desktop VI `829a0d89703c47d7bbfe5bc150ab8e96` · Mobile JA `99f1b398a66b4f22b9714fd552e56f1f` (Project `7417728964813785770`, Design System `assets/14990303654192124401`)
- **Dữ liệu đo:** [`metrics.json`](metrics.json) · `playwright-results.json`, `playwright-prod-results.json`, `reg-t005c-results.json`, `reg-t006-results.json` *(dữ liệu JSON thô & ảnh chụp lưu cục bộ, không đưa lên Git)*

---

## 1. Nhật ký lỗi đã phát hiện, được duyệt và kiểm thử lại (`L01` – `L09`)

*(Lưu giữ đầy đủ kết quả FAIL / thiếu bằng chứng lượt đầu trước khi sửa theo đúng quy tắc báo cáo.)*

| Mã | Mô tả ngắn & Mức ảnh hưởng | Kết quả trước sửa | Phương án đã duyệt | Kết quả sau sửa |
|---|---|---|---|---|
| **L01** | Test T007 kỳ vọng sai mã lỗi `MISSING_IDEMPOTENCY_KEY` thay vì `INVALID_IDEMPOTENCY_KEY` của `IdempotencyHeaderSupport` *(Thấp)* | FAIL (`64/67`) | Sửa assertion trong `JobDescriptionApiIntegrationTest.java:631` khớp `INVALID_IDEMPOTENCY_KEY` + `idempotency.key.required` | **PASS** |
| **L02** | Test `TC-050` dùng `req.has("startOffset")` trả `true` cho JSON `"startOffset": null` *(Trung bình)* | FAIL (`64/67`) | Phương án A: giữ nguyên JSON `startOffset: null, endOffset: null` ở `JdRequirementItem.java`, sửa assertion sang `req.path(...).isNull()` | **PASS** |
| **L03** | Dữ liệu test cụm từ lặp đặt từ `"required"` dưới tiêu đề `[PREFERRED]` gây xung đột dấu hiệu *(Thấp)* | FAIL (`66/67`) | Giữ ưu tiên từ khóa trực tiếp ở bộ trích xuất; đổi câu lặp sang cụm trung tính `"Java backend development."` trong `JobDescriptionApiIntegrationTest.java` | Bộc lộ **L07** → **PASS** sau khi sửa L07 |
| **L04** | Mock `t007-api-contract.spec.js` đặt cứng `endOffset: 33` lệch 1 ký tự so với độ dài `'Javaの基礎知識は必須です'` (`20..34`) *(Thấp)* | FAIL (`14/17`) | Tính động `startOffset`/`endOffset` từ `SAMPLE_JD_T007.indexOf(quote)` trong test | **PASS** |
| **L05** | Mock nhánh `JOB404` chỉ trì hoãn `100ms` khiến click thứ 2 của Playwright bắn sau khi request 1 đã hoàn tất *(Thấp–TB)* | FAIL (`14/17`) | Dùng cờ Promise giữ request 1 in-flight, khẳng định nút `disabled` + kích hoạt bấm trùng rồi mới giải phóng | **PASS** |
| **L06** | Test IME `I18N-04` khẳng định `html[lang="ja"]` trước `compositionend` (trong khi `PreferencesContext` cố ý hoãn tới sau `compositionend`) *(Trung bình)* | FAIL (`14/17`) | Giữ cơ chế bảo vệ IME của `PreferencesContext.jsx`; kiểm tra `html[lang="vi"]` khi đang ghép và `html[lang="ja"]` ngay sau `Input.insertText('予約')` | Phần IME **PASS**; bộc lộ **L08** ở kiểm tra `localStorage` → **PASS** sau khi sửa L08 |
| **L07** | Regex `MUST_HEADING_PATTERN` thiếu tiêu đề ngắn `MUST`, `[MUST]`, `MUST:`, `REQUIRED` *(Trung bình — lỗi thực tế ở bộ trích xuất)* | FAIL (`66/67`) | Đồng bộ regex `must(?:\s*-?\s*have)?` và `required(?:\s+qualifications?)?` ở cả `LocalSimulatedJdExtractor.java` và `jobDescription.js`; bổ sung test cả 6 biến thể tiêu đề + kiểm tra từ khóa giữa câu không bị nhận nhầm | **PASS** (`74/74` Backend, `18/18` Frontend T007) |
| **L08** | Test IME đọc sai tên khóa `localStorage` (`ijca.preferences.v1` thay vì `ijca.guest.preferences.v1`) *(Thấp)* | FAIL (`16/17`) | Import trực tiếp `GUEST_PREFERENCES_STORAGE_KEY` từ `preferencesStorage.js` và truyền vào `page.evaluate` | **PASS** (`18/18` Frontend T007) |
| **L09** | Thiếu bằng chứng kiểm soát request mạng ở chế độ demo `?demo=1` (chưa gắn `page.on('request')` trước khi mở trang) và thiếu bằng chứng kiểm soát outbound URL bên ngoài ở Backend (`javascript:`, `.invalid`, runtime loopback trap & ArchUnit) *(Trung bình)* | Thiếu bằng chứng kiểm thử tường minh trước khi Git | Chỉ bổ sung kiểm thử (không sửa mã nghiệp vụ): (1) Frontend gắn `page.on('request')` trước `page.goto('/job-descriptions?demo=1')`, tách minh bạch tài nguyên tĩnh hợp lệ vs thao tác nhập/phân tích, khẳng định `0` POST JD, `0` poll jobs, `0` truy cập `sourceUrl`, `0` rò rỉ JD qua URL/headers/body; (2) Backend thêm kiểm thử `http://` & `javascript:` trả `422`, `https://nonexistent.invalid/...` lưu nguyên văn, socket bẫy loopback `127.0.0.1` đạt `0` kết nối TCP, và quy tắc ArchUnit cấm HTTP/Socket client trong `com.ijca.modules.opportunities..` | **PASS** (`75/75` Backend, `18/18` Frontend T007, `5/5` Prod Preview, `82/82` hồi quy T003B–T006) |

---

## 2. Tổng hợp kết quả kiểm thử toàn hệ thống (Lượt cuối cùng)

| Hạng mục kiểm thử | Môi trường / Hình thức | Kết quả cuối | Ghi chú |
|---|---|---:|---|
| **Backend (`.\mvnw.cmd verify`)** | PostgreSQL 16 thật (Testcontainers `ijca_test_clean`) + Flyway `V1–V3` + ArchUnit `7/7` + OpenAPI 3.1 | **75/75 PASS** (`50.8s`) | Gồm 1/1 `JobDescriptionApiDisabledByDefaultTest`, 8/8 `JobDescriptionApiIntegrationTest` (`TC-049`, `TC-050`, biên `49/50/30000/30001`, Unicode/emoji/cụm lặp, `BR-004`/`005`/`006`/`018`/`029`, Idempotency `202`/`409`, `L09` gồm `http://` + `javascript:` → `422`, `https://nonexistent.invalid/...` lưu nguyên văn, bẫy loopback `127.0.0.1` đạt `0` TCP connections & ArchUnit cấm outbound HTTP/Socket), 7/7 `LocalSimulatedJdExtractorTest` (`L07`) |
| **Frontend Production Build (`npm run build`)** | Build thật (`vite build`) | **PASS** (`2.12s`) | 55 modules, giữ tách riêng chunk `dist/assets/ja-CBfRxyxb.js` |
| **Frontend T007 UI, Responsive, TC-049/TC-050, IME `I18N-04` & Contract Mock (`playwright.t007.config.js`)** | Chromium DEV Demo + HTTP Mock | **18/18 PASS** (`37.4s`) | 10/10 viewport × VI/JA (`1280×620`, `1366×650`, `768×1024`, `390×844`, `360×800`) đạt `overflowX = 0`, `overflow-x !== hidden`, `0` lỗi Console; 3/3 API contract (`202` → poll `GET /api/v1/jobs/{id}`, retry cùng `Idempotency-Key`, `422`/`403`/`404`/`409` & khóa double-submit); `TC-049`, `TC-050`, biên `49/50`, `I18N-04` IME, đồng bộ `L07` và `L09` giám sát `page.on('request')` từ trước khi mở trang |
| **Production Preview `dist/` với đúng CORS (`playwright.prod.config.js`)** | Build `dist/` nối Backend tạm `8082` (`ACAO=http://127.0.0.1:4173`) | **5/5 PASS** | 2 T004C + 1 T005C + 1 T006 + 1 T007 (`/job-descriptions?demo=1` trên `dist/` tắt hoàn toàn DEV demo, chặn `POST` khi chưa xác thực, đổi VI→JA giữ nguyên bản nháp) |
| **Hồi quy T003B + T004C (`npm run test:e2e`)** | Chromium | **45/45 PASS** | 19 T003B + 26 T004C; bảo toàn toàn bộ báo cáo/metrics cũ |
| **Hồi quy T005C (`playwright.t005c.config.js`)** | Chromium | **23/23 PASS** (`35.9s`) | Bảo toàn toàn bộ báo cáo/metrics cũ |
| **Hồi quy T006 (`playwright.t006.config.js`)** | Chromium | **14/14 PASS** (`20.7s`) | Bảo toàn toàn bộ báo cáo/metrics cũ |
| **Luồng End-to-End thật có JWT + `FR-DATA-001` + `ai_job` dùng chung** | Phụ thuộc T029 / FR-DATA-001 / assistant `ai_job` | **BLOCKED** | `app.api.job-descriptions.enabled=false` mặc định; `DefaultJdContentPermissionPort` fail-closed (`403`); nghiệp vụ Backend đã xác minh trên PostgreSQL 16 thật (Testcontainers) và Frontend hợp đồng đã xác minh bằng HTTP mock |
| **Kiểm thử thủ công trên điện thoại thật & bộ gõ tiếng Nhật Windows thực tế** | Thủ công | **CHƯA KIỂM** | Chờ bạn kiểm tra trực tiếp trên thiết bị thật |
