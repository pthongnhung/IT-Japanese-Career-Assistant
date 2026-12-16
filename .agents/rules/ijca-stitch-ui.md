---
trigger: always_on
description: "IT Japanese Career Assistant • Dùng Google Stitch qua MCP cho mọi phần giao diện, triển khai bằng React và Tailwind."
---

# Giao diện IT Japanese Career Assistant

Áp dụng cho dự án đang mở. Đọc phiếu tương ứng trong `docs/ijca/tasks/` nếu có mã Txxx. Tách công việc có thay đổi giao diện khỏi phần xử lý bên dưới.

## Khi nào dùng Stitch

- Với mọi thay đổi người dùng nhìn thấy hoặc tương tác được, dùng Google Stitch qua MCP trước khi sửa giao diện. Bao gồm màn hình, bố cục, component, biểu mẫu, thông báo, bố cục trên điện thoại và hiển thị tiếng Việt hoặc tiếng Nhật.
- Khi đã có thiết kế phù hợp, đọc lại màn hình hoặc quy chuẩn đó trong Stitch và tái sử dụng. Khi thiếu hoặc cần thay đổi, tạo hoặc chỉnh đúng phần liên quan qua Stitch. Tránh sinh lại cả màn hình vì một nhãn hoặc một lỗi nhỏ.
- Với công việc chỉ liên quan PostgreSQL, Flyway, API, thuật toán, kiểm thử tự động hay CI/CD, không gọi Stitch. Khi công việc có cả hai phần, tiếp tục phần kỹ thuật độc lập nếu thiết kế đang chờ.
- Nếu yêu cầu chỉ là kiểm tra kết nối hoặc lập kế hoạch, không tạo dự án, màn hình hay sửa mã. T002 chỉ có dữ liệu. T003 có khung hiển thị Việt – Nhật, xem `docs/ijca/stitch/T003-UI.md`.

## Cách làm

1. Đối chiếu yêu cầu với giao diện hiện có và chương 12, 17 của `docs/ijca/srs/SRS.md`. Chỉ làm phần được giao. Nếu cần, xem hướng dẫn chọn màn hình trong `docs/ijca/stitch/HUONG_DAN.md`.
2. Xác nhận công cụ Stitch MCP có mặt bằng một thao tác đọc thực tế. Dùng mã dự án đã được xác nhận hoặc tìm dự án tên “IT Japanese Career Assistant”. Nếu chưa có, tạo một lần khi bắt đầu việc thiết kế được giao. Nếu trùng tên, yêu cầu người dùng chọn đúng dự án. Không sửa dự án khác.
3. Chỉ gửi cho Stitch mô tả giao diện cần thiết, nhãn, trạng thái và dữ liệu giả. Không gửi tệp .env, khóa, token, thông tin người thật, CV thật, mã nguồn riêng, ảnh chụp có dữ liệu cá nhân hoặc toàn bộ SRS. Không ghi thông tin xác thực vào mã.
4. Dùng chung bảng màu, kiểu chữ hỗ trợ dấu tiếng Việt và ký tự Nhật, khoảng cách, nút và trường nhập. Khi có kết quả, kiểm tra bản xem trước, mã dự án và mã màn hình. Ghi tham chiếu cùng các quyết định thiết kế vào `docs/ijca/stitch/DESIGN.md`, tạo nếu chưa có. Giữ lại quy ước và tham chiếu cũ còn dùng được.
5. Nếu người dùng yêu cầu duyệt mẫu trước, trả bản xem trước hoặc liên kết thật rồi chờ. Với yêu cầu triển khai trực tiếp, dùng mẫu Stitch để xây component React, JavaScript, Vite và Tailwind CSS theo cấu trúc hiện có. Giữ nguyên hợp đồng API, dữ liệu động và logic đã chạy. Không thay bằng ảnh hoặc HTML mẫu cố định.
6. Dùng khóa dịch vi và ja. Giữ riêng ngôn ngữ giao diện, tác vụ và phản hồi. Kiểm tra màn hình rộng, điện thoại, điều hướng bàn phím, focus, độ tương phản, chữ dài và trạng thái trống, tải, thành công, lỗi khi phù hợp. Không dùng màu làm dấu hiệu duy nhất.
7. Chạy kiểm thử và build khả dụng, đối chiếu giao diện chạy thật với mẫu Stitch. Báo cáo bằng tiếng Việt, gồm màn hình đã dùng, tệp đã sửa, kết quả đã kiểm tra và phần còn chờ. Không coi build thành công là bằng chứng đã thử giao diện trên trình duyệt.

Nếu Stitch chưa kết nối, không đủ quyền, hết lượt hoặc chưa trả kết quả, nêu rõ tình trạng. Kiểm tra thao tác đang chạy trước khi gửi lại để tránh trùng. Không tự dựng một thiết kế mới thay Stitch khi chưa được người dùng đồng ý. Không báo đã dùng Stitch nếu chưa có kết quả thật.
