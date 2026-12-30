# ERROR_LOG · Nhật ký Lỗi & Bằng chứng Trước/Sau

Mọi lỗi phát sinh trong quá trình phát triển từ T010 trở đi được ghi nhận tại đây theo 4 cấp độ (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`) định nghĩa tại `AGENTS.md` và `QUALITY_GATES.md`.

---

## Giai đoạn T010 (Mốc khởi đầu nhật ký tập trung — Đã đóng 8/8)

| Mã | Mức độ | Tệp | Trước khi sửa | Nguyên nhân đã xác minh | Sau khi sửa & Bằng chứng kiểm lại |
|---|---|---|---|---|---|
| `T010-L01` | `LOW` | `CvApiIntegrationTest.java` | `9/10` bài `ERROR` (`invalid input syntax for type json`) | Hàm seed test truyền chuỗi thường vào cột `profile_fact.value` kiểu `jsonb`. | Chuẩn hóa 4 bản ghi seed sang `{"text":"..."}` đúng `ProfileService.parseGeneralFact`. |
| `T010-L02` | `LOW` | `t010-ui-responsive.spec.js` | `1/6` bài FAIL ở `forbiddenRequests` | Bộ lọc mạng đánh dấu 22 request `GET` Google Fonts hợp lệ từ `index.html`. | Phân loại riêng HTTPS `GET` stylesheet/font đúng hostname & họ font khai báo; quét rò dữ liệu CV trên URL/headers/Referer/body; cấm `100%` `/api/...`. |
| `T010-L03` | `LOW` | `t010-ui-responsive.spec.js` | `2/6` bài FAIL (strict mode 2 nút `日本語`/`Tiếng Việt`) | Selector toàn trang trùng giữa Header `uiLang` và form `taskLang`. | Giới hạn selector đổi `uiLang` trong `page.locator('header')`, xác minh không đổi `taskLang`/`feedbackLang`. |
| `T010-L04` | `MEDIUM` | `CvApiIntegrationTest.java` | Bài thứ 10 `ERROR` (`ijca-hikari-pool` cạn `10/10`) | Phương thức kiểm tra Testcontainers riêng gọi `dataSource.getConnection()` không đóng kết nối. | Tái sử dụng `PostgresContainerSupport.assertConnectedToIsolatedTestContainer` (`try-with-resources`), `0` rò kết nối. |
| `T010-L05` | `LOW` | `t010-ui-responsive.spec.js` | Bài 5 (`I18N-04`) FAIL | Assertion kiểm tra đổi tiêu đề JA trước khi `compositionend` xảy ra, trái hành vi trì hoãn của `PreferencesContext`. | Kiểm thử bằng Chromium CDP (`Input.imeSetComposition` + `Input.insertText`) giống T004C. |
| `T010-L06` | `MEDIUM` | `CvBuilderPage.jsx` | Banner thành công giữ chữ VI trên màn hình Mobile JA | Lưu chuỗi dịch sẵn trong state thay vì trạng thái có cấu trúc. | Lưu `successNotice`/`errorState` có cấu trúc, dịch động theo `uiLang` không dịch tên CV; thêm hồi quy VI → JA → VI. |
| `T010-L07` | `LOW` | `t010-ui-responsive.spec.js` | Bài 5 lệch `scrollY` (`120` → `0`) | Cuộn `120px` đẩy `<header>` (`64px`, không sticky) khỏi viewport khiến Playwright tự cuộn về `0`. | Dùng `scrollY=12px` (`> 0`, nút Header trọn trong viewport), xác minh lệch `<= 2px` trước click/trong composition/sau commit. |
| `T010-L08` | `LOW` | `CvApiIntegrationTest.java` | Bài 10 FAIL lệch 1 khoảng trắng `{"text": "..."}` | PostgreSQL `jsonb::text` chuẩn hóa chèn 1 khoảng trắng sau `:`. | Parse bằng `ObjectMapper.readTree(...)` trên cả API và DB, kiểm đúng 1 khóa `text`, kiểu chuỗi và nội dung nguyên vẹn. **Kết quả cuối T010: `243/243` PASS.** |

---

## Giai đoạn Sprint S1 (`feature/S01-auth-consent` — Đã đóng 5/5)

| Mã | Mức độ | Tệp | Trước khi sửa | Nguyên nhân đã xác minh | Sau khi sửa & Bằng chứng kiểm lại |
|---|---|---|---|---|---|
| `S01-L01` | `LOW` | `AuthController.java` | Lỗi biên dịch dòng 148 (`HeadersBuilder<?>` không ép được sang `BodyBuilder`) | `ResponseEntity.noContent()` trả về `HeadersBuilder<?>`. | Đổi kiểu biến sang `ResponseEntity.HeadersBuilder<?>`; biên dịch `203` file sạch + `7/7` ArchUnit PASS. |
| `S01-L02` | `MEDIUM` | `CandidateNoSeedTest.java` | CI S0 trên Linux (`Run 52484565545`) FAIL `expected: 0 but was: 3` (`account`) | `CandidateNoSeedTest` dùng chung static container `PostgresContainerSupport`; trên Linux JUnit chạy `ProfileApiIntegrationTest` trước để lại 3 dòng `account`. | Cấp riêng `@Container PostgreSQLContainer("postgres:16-alpine")` (`ijca_test_noseed`) để kiểm Flyway V1–V7 từ DB thực sự rỗng, giữ nguyên 100% assertion + thêm kiểm bảng `auth_session`, `data_grant`. `113/113` PASS. |
| `S01-L03` | `LOW` | `AuthAndSessionApiIntegrationTest.java` | `tc007AndTc008` FAIL `No value at JSON path $.code` trên `Origin: https://evil.example.invalid` | `CorsFilter` của Spring Security chặn sớm origin lạ bằng `403` plain-text trước khi vào controller. | Giữ kiểm `403` cho origin lạ bị CORS chặn và bổ sung ca thiếu header `Origin` kiểm `403 INVALID_ORIGIN` chuẩn `application/problem+json`. `8/8` PASS. |
| `S01-L04` | `LOW` | `S1CrossModuleJwtIntegrationTest.java` | FAIL `404` ở `GET /me/preferences` và `422` ở `PUT /me/target` & `POST /job-descriptions` | Tài khoản mới chưa khởi tạo `preference` (`PUT If-None-Match: *`), và payload mẫu test lệch tên trường OpenAPI T005/T007 (`roleCode`/`level`/`japaneseLevel`/`goal`, `text`/`taskLang`/`feedbackLang`). | Chỉnh đúng hợp đồng OpenAPI T004/T005/T007 trong test; xác minh JWT thật + `FR-DATA-001` (`403` -> `202` -> `403`). `1/1` PASS. |
| `S01-L05` | `LOW` | `OpenApiLocalDocsEnabledTest.java` | `businessV1GroupShouldContainNoFakeEndpointsYet` FAIL (`$.paths` không còn rỗng) | Test từ T003A kỳ vọng chưa có endpoint `/api/v1/**`; S1 đã triển khai thật 12 endpoint AUTH/DATA. | Cập nhật kiểm chính xác 12 endpoint S1 đã bật có mặt trong `02-business-api-v1` và 5 nhóm flag đang tắt (`preferences`, `target`, `profile`, `job-descriptions`, `cvs`) không xuất hiện. `3/3` PASS. |

---

## Mẫu ghi mới cho Sprint S2+

```markdown
| `S01-L01` | `LOW` | `File.java` | Lỗi trước khi sửa | Nguyên nhân | Cách sửa + lệnh kiểm lại PASS |
```
