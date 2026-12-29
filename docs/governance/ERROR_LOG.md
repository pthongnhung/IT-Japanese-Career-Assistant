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

## Mẫu ghi mới cho Sprint S1+

```markdown
| `S01-L01` | `LOW` | `File.java` | Lỗi trước khi sửa | Nguyên nhân | Cách sửa + lệnh kiểm lại PASS |
```
