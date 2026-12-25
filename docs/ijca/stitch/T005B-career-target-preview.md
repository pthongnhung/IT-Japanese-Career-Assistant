# T005B · Danh mục bản xem trước thiết kế “Mục tiêu ứng tuyển” (Google Stitch)

- **Dự án Stitch:** `IT Japanese Career Assistant` (`projects/7417728964813785770`) — https://stitch.withgoogle.com/projects/7417728964813785770
- **Design System:** `IJCA Pine Teal & Warm Stone Minimalist Design System` (`assets/14990303654192124401`)
- **Tài liệu quy chuẩn & bàn giao chi tiết:** [T005-UI.md](T005-UI.md)
- **Trạng thái hiện tại:** ✅ **Đã duyệt thiết kế T005B** (kèm tinh chỉnh bố cục thanh tiến trình đồng nhất, cân hàng N1 trên laptop và tối ưu 1366×650 / 1280×620 / 360px khi triển khai T005C — **chưa nghiệm thu mã**)

---

## 1. Bốn màn hình xem trước đã xác minh qua Stitch MCP

| Ký hiệu | Tên màn hình | Screen ID thực tế | Mục tiêu thiết kế | Kích thước ảnh xuất Stitch | Liên kết Stitch / Tài nguyên ảnh |
|---|---|---|---|---|---|
| **A** | `T005-CareerTarget-Form-Desktop-VI` | `d2a6fabdacb84eb5be606bac80207f1d` | `1366 × 650px` *(dự liệu `1280 × 620px`)* | `2560 × 2048px` (PNG Retina 2×) | `projects/7417728964813785770/files/8d4e37af00f843ed8e324fbab897671f` |
| **B** | `T005-CareerTarget-Review-Desktop-VI` | `e9c660cb9d56457c96d0e506030a1a4c` | `1366 × 650px` | `2560 × 2048px` (PNG Retina 2×) | `projects/7417728964813785770/files/62e9cca238294f3fa90fb4a2a57c6a24` |
| **C** | `T005-CareerTarget-Form-Mobile-JA` | `6bb8d27d47ae426194dd22396ee28a44` | `390 × 844px` *(dự liệu `360px`)* | `780 × 2230px` (PNG Retina 2×, cuộn dọc) | `projects/7417728964813785770/files/e7722fd669564a33ab2d6cc5e4303526` |
| **D** | `T005-CareerTarget-Review-Mobile-JA` | `e6c404df7e864db0a7231c200ac14e7b` | `390 × 844px` | `780 × 1794px` (PNG Retina 2×, cuộn dọc) | `projects/7417728964813785770/files/8e43d3a13ec54e06b5c680547903a9f1` |

> **Ghi chú đối chiếu:** Bản nháp đầu của màn hình C (`abf4422074b94f46aff85ccbe54dd47d`) bị cắt chữ tên sản phẩm trên Mobile Header nên đã được tinh chỉnh qua `edit_screens` sang Screen ID `6bb8d27d47ae426194dd22396ee28a44` (tên `IT Japanese / Career Assistant` xuống 2 dòng gọn gàng, khớp đồng bộ với màn hình D). Ảnh PNG tải trực tiếp từ Stitch qua `download_file` được đính kèm trong artifact xem trước của phiên để người dùng duyệt trực quan mà không đưa file ảnh nhị phân dung lượng lớn vào Git.

---

## 2. Kết quả tự rà soát từng mẫu trước khi trình duyệt

- **Tên, ngôn ngữ & tính nhất quán:** Màn hình A & B thuần Tiếng Việt; màn hình C & D thuần Tiếng Nhật (chỉ giữ tên sản phẩm và bộ chuyển ngôn ngữ `Tiếng Việt | 日本語` / `VI | 日本語`).
- **Thứ tự đúng 4 trường bắt buộc:** `Vị trí ứng tuyển` (`Backend Developer` / `バックエンドエンジニア`, không lộ mã `BACKEND`) → `Cấp độ ứng tuyển` (`Intern` / `インターン`) → `Trình độ tiếng Nhật tự đánh giá` (`N4`, có rõ lựa chọn `Chưa có nền tảng` / `未学習` và ghi chú không thay thế chứng chỉ JLPT) → `Mục tiêu nghề nghiệp` (`50/500` ở mẫu VI và `38/500` ở mẫu JA, kèm liên kết `Xem ví dụ` / `入力例を見る`).
- **Hành động ở 2 bước:** Bước 1 có `Xem lại` / `入力内容を確認` (chưa lưu) và `Bỏ qua lúc này` / `今はスキップ`; Bước 2 có `Chỉnh sửa` / `修正する` và `Xác nhận và lưu` / `確定して保存` kèm ghi chú điểm chuyển sang bước chọn dữ liệu cho AI.
- **Giới hạn xác minh:** Đây là rà soát trên bản vẽ Stitch; kiểm thử responsive thực tế ở `1366×650`, `1280×620`, `390×844`, `360×800`, điều hướng bàn phím, IME tiếng Nhật và tương tác API sẽ thực hiện ở **T005C** bằng Playwright sau khi thiết kế được duyệt.
