# Dùng Google Stitch cho IT Japanese Career Assistant

## Thiết lập một lần

1. Giải nén gói bổ sung vào thư mục gốc chứa `frontend`, `backend` và `docs`. Sau khi giải nén, tệp quy tắc nằm tại `.agents/rules/ijca-stitch-ui.md`. Nếu đã có tệp cùng tên, đối chiếu thay đổi trước khi chép. Gói này không chứa thông tin đăng nhập.
2. Trong Antigravity IDE, chọn dấu ba chấm ở khung Agent, chọn **MCP Servers**, tìm **Stitch** và chọn **Install**. Trong Antigravity App, mở **Customizations → Installed → MCP Servers → Add MCP Server** và tìm Stitch.
3. Làm theo màn hình xác thực. Nếu cần API key, mở [Google Stitch](https://stitch.withgoogle.com/), chọn ảnh đại diện, **Stitch settings → API key → Create key**. Chỉ nhập khóa vào ô cấu hình Stitch MCP. Không gửi khóa qua chat hoặc lưu vào repo và biến VITE_.
4. Mở cuộc trò chuyện mới trong dự án và gửi lời kiểm tra dưới đây. Nếu không thấy quy tắc trong IDE, kiểm tra vị trí tệp và mục **… → Customizations → Rules**.

## Prompt kiểm tra kết nối

```text
Kiểm tra quy tắc ijca-stitch-ui đang hoạt động trong dự án này.
Dùng Stitch MCP liệt kê dự án bằng thao tác chỉ đọc. Chỉ báo kết nối
thành công hay lỗi và có tìm thấy IT Japanese Career Assistant không.
Danh sách rỗng sau một lệnh thành công là hợp lệ. Không tạo, sửa
hoặc xóa bất kỳ nội dung nào. Không chuyển sang task khác.
```

## Prompt khi đã đến T003

```text
Thực hiện T003 theo docs/ijca/tasks/T003.md. Phần UI dùng Google
Stitch MCP theo docs/ijca/stitch/T003-UI.md, tái sử dụng dự án
IT Japanese Career Assistant. Nếu chưa có dự án thì tạo một lần.
Đưa bản xem trước desktop và điện thoại để tôi duyệt trước khi sửa UI.
Tiếp tục phần OpenAPI và CI độc lập trong phạm vi T003. Giữ luồng T001.
```

Khi đã duyệt mẫu, gửi “Triển khai mẫu Stitch tôi vừa chọn bằng React và Tailwind, kiểm tra hai ngôn ngữ, nút thử lại và API thật. Báo kết quả đã chạy.”

## Đối chiếu các màn hình theo SRS

| Màn hình | Việc áp dụng Stitch | Ví dụ task |
|---|---|---|
| UX-01 · Tài khoản | Ngôn ngữ, đăng ký, xác minh, quản lý phiên | T004, T027–T033 |
| UX-02 · Hướng dẫn ban đầu | Vị trí, cấp độ, tiếng Nhật và mục tiêu | T005 |
| UX-03 · Hồ sơ | Nhập dự án, rà soát từng trường của CV tải lên | T006, T034–T036 |
| UX-04 · JD và CV | Đối chiếu JD, so sánh bản gốc và đề xuất, duyệt chỉnh sửa | T007–T012, T017–T019 |
| UX-05 · Luyện tập | Hỏi đáp, nhận xét, luyện giọng nói | T020–T022, T094–T098 |
| UX-06 · Soạn thư | Soạn nháp, so sánh, sửa và sao chép | T045–T046 |
| UX-07 · Cơ hội | Quản lý đơn và lịch phỏng vấn | T023, T047, T072–T074 |
| UX-08 · Tổng quan | Thống kê, trạng thái trống và việc tiếp theo | T024, T048, T081 |
| UX-09 · Quản trị | Tài khoản, quyền, nội dung và báo cáo | T057–T062, T084–T088 |

Các mã là ví dụ để tra cứu. Trong mỗi việc, chỉ gửi phần có giao diện sang Stitch. Áp dụng quy tắc tương tự cho những thay đổi giao diện khác ngoài bảng. Nếu chỉ làm migration, truy vấn, CI hoặc kiểm thử thì không cần thiết kế mới.

## Tài liệu tham khảo

- [Google Codelabs · Kết nối Antigravity IDE với Stitch](https://codelabs.developers.google.com/design-to-code-with-antigravity-stitch)
- [Google Antigravity · MCP](https://antigravity.google/docs/mcp/)
- [Google Antigravity · Workspace rules](https://antigravity.google/docs/rules/)
- [Đặc tả dự án, chương 12 và 17](../srs/SRS.md)
