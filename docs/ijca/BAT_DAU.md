# IT Japanese Career Assistant · Bắt đầu code

## Mở đúng thư mục

Giải nén sao cho thư mục dự án chứa `docs/ijca/`. Nếu máy đã có mã nguồn, đặt thư mục tài liệu này cạnh mã hiện có. Nếu trùng tên, so sánh trước khi chép. Mở **thư mục gốc dự án** bằng công cụ lập trình có AI để AI đọc được cả mã nguồn lẫn tài liệu.

## Lệnh đầu tiên

```text
Đọc docs/ijca/tasks/T001.md, kiểm tra thư mục đang mở và chỉ thực hiện T001.
Hãy tạo hoặc sửa trực tiếp các tệp cần thiết, chạy kiểm thử rồi chỉ tôi cách chạy lại trên máy.
Nếu thiếu công cụ, ghi rõ phần chưa chạy được. Dừng trước T002.
```

Nếu dùng khung chat không đọc được thư mục, mở [T001.md](tasks/T001.md) rồi dán nguyên nội dung và gửi kèm cấu trúc dự án đang có. Khi cần trao đổi về mã, chỉ gửi phần liên quan, loại mật khẩu, khóa API và hồ sơ thật.

## Ngày 1 · 4 giờ

| Thứ tự | Dự kiến | Kết quả cần tự kiểm tra |
|---|---:|---|
| [T001](tasks/T001.md) | 1,5 giờ | Đọc README để chạy React, Spring Boot và PostgreSQL. Xác nhận backend kết nối được cơ sở dữ liệu. |
| [T002](tasks/T002.md) | 1 giờ | Chạy Flyway, nạp [hai hồ sơ giả](mau/ung-vien.json). Kiểm tra từng tài khoản chỉ đọc được dự án của mình. |
| [T003](tasks/T003.md) | 1,5 giờ | Kiểm hợp đồng OpenAPI, chạy kiểm thử trong CI, hiển thị giao diện Việt – Nhật. |

Khi đã tự kiểm tra kết quả, cập nhật trạng thái ở cột E và giờ thực tế ở cột I của **Task theo tuần**. Ghi kết quả kiểm thử ở cột K bên dưới ghi chú gốc. Chuyển sang mã tiếp theo bằng cách thay mã trong lệnh. Nếu cần sửa lỗi, giữ nguyên mã và gửi lệnh đã chạy cùng thông báo lỗi đã loại thông tin riêng tư.

## Nguồn để giao việc

- **Lịch theo ngày** cho biết nhóm việc ở cột D, mục tiêu ở E, phần giao cho AI ở J và phần tự kiểm tra ở K. Mục tiêu của cả ngày có thể cần nhiều việc.
- **Task theo tuần** xác định phạm vi cụ thể ở cột C và đầu ra ở K. Cột G cho mã FR để đối chiếu **Tính năng**, cột J và K. Ví dụ, T001 liên quan đến FR-AUTH-003 nhưng xác thực được làm ở T029.
- [SRS](srs/SRS.md) mô tả yêu cầu sản phẩm. Chương 14 nói về dữ liệu, chương 15 về kiến trúc, chương 16 về API, chương 19 về kiểm thử và chương 20 về môi trường. Dùng lịch Excel rút gọn để xác định thứ tự, vì chương 22 là lộ trình ban đầu.
- [Yêu cầu](srs/requirements.json), [hợp đồng API](srs/openapi.yaml), [ma trận truy vết](srs/traceability.json) và [ca kiểm thử](srs/test-cases.json) giúp kiểm một tính năng khi triển khai đến phần đó. [Kết quả AI mẫu](srs/cv-review.example.json) và [schema](srs/cv-review.schema.json) dành cho phần rà soát CV.

Bộ này chứa tài liệu giao việc và dữ liệu mẫu, chưa chứa mã ứng dụng. Các phiếu dựa trên lịch 6 tuần ngày 14/12/2026. Nếu chỉnh Excel sau này, hãy cung cấp nội dung mới cho AI vì các tệp Markdown không tự đồng bộ.

## Tra mã theo ngày

Chọn mã để mở đúng phiếu. Mỗi phiếu có thể dùng làm prompt.

| Tuần | Ngày dự kiến | Mục tiêu cuối ngày | Phiếu công việc |
|---|---|---|---|
| 1 | 14/12/2026 | Chạy ứng dụng trên máy cá nhân | [T001](tasks/T001.md) · [T002](tasks/T002.md) · [T003](tasks/T003.md) |
| 1 | 15/12/2026 | Nhập mục tiêu và dự án bằng VI hoặc JA | [T004](tasks/T004.md) · [T005](tasks/T005.md) · [T006](tasks/T006.md) |
| 1 | 16/12/2026 | Dán JD, đối chiếu yêu cầu và tạo CV | [T007](tasks/T007.md) · [T008](tasks/T008.md) · [T009](tasks/T009.md) · [T010](tasks/T010.md) |
| 1 | 17/12/2026 | Xuất PDF và kết nối AI mô phỏng | [T011](tasks/T011.md) · [T012](tasks/T012.md) · [T013](tasks/T013.md) · [T014](tasks/T014.md) |
| 1 | 18/12/2026 | Duyệt từng gợi ý sửa CV | [T015](tasks/T015.md) · [T016](tasks/T016.md) · [T017](tasks/T017.md) · [T018](tasks/T018.md) · [T019](tasks/T019.md) |
| 1 | 19/12/2026 | Luyện 3 câu Backend rồi lưu một đơn | [T020](tasks/T020.md) · [T021](tasks/T021.md) · [T022](tasks/T022.md) · [T023](tasks/T023.md) |
| 1 | 20/12/2026 | Demo từ chọn vị trí đến lưu đơn | [T024](tasks/T024.md) · [T025](tasks/T025.md) · [T026](tasks/T026.md) |
| 2 | 21/12/2026 | Đăng ký và đăng nhập có xác minh | [T027](tasks/T027.md) · [T028](tasks/T028.md) · [T029](tasks/T029.md) |
| 2 | 22/12/2026 | Quản lý phiên và khôi phục mật khẩu | [T030](tasks/T030.md) · [T031](tasks/T031.md) · [T032](tasks/T032.md) · [T033](tasks/T033.md) |
| 2 | 23/12/2026 | Nhập tệp và xác nhận từng trường | [T034](tasks/T034.md) · [T035](tasks/T035.md) · [T036](tasks/T036.md) · [T037](tasks/T037.md) |
| 2 | 24/12/2026 | Xóa dữ liệu, phục hồi CV và giữ dự toán | [T038](tasks/T038.md) · [T039](tasks/T039.md) · [T040](tasks/T040.md) · [T041](tasks/T041.md) |
| 2 | 25/12/2026 | Kết nối AI và soạn email nháp | [T042](tasks/T042.md) · [T043](tasks/T043.md) · [T044](tasks/T044.md) · [T045](tasks/T045.md) · [T046](tasks/T046.md) |
| 2 | 26/12/2026 | Kiểm thử hành trình ứng tuyển | [T047](tasks/T047.md) · [T048](tasks/T048.md) · [T049](tasks/T049.md) · [T050](tasks/T050.md) · [T051](tasks/T051.md) · [T052](tasks/T052.md) |
| 2 | 27/12/2026 | Đánh giá điều kiện thử MVP | [T053](tasks/T053.md) · [T054](tasks/T054.md) · [T055](tasks/T055.md) · [T056](tasks/T056.md) |
| 3 | 28/12/2026 | Phân quyền và khóa tài khoản | [T057](tasks/T057.md) · [T058](tasks/T058.md) |
| 3 | 29/12/2026 | Quản lý vai trò và nội dung | [T059](tasks/T059.md) · [T060](tasks/T060.md) |
| 3 | 30/12/2026 | Phát hành và khôi phục prompt | [T061](tasks/T061.md) · [T062](tasks/T062.md) |
| 3 | 31/12/2026 | Tư vấn nối tiếp và hồ sơ Nhật | [T063](tasks/T063.md) · [T064](tasks/T064.md) · [T065](tasks/T065.md) |
| 3 | 01/01/2027 | Lập kế hoạch cải thiện | [T066](tasks/T066.md) · [T067](tasks/T067.md) · [T068](tasks/T068.md) |
| 3 | 02/01/2027 | Mô phỏng giao tiếp công sở | [T069](tasks/T069.md) · [T070](tasks/T070.md) · [T071](tasks/T071.md) |
| 3 | 03/01/2027 | Lịch phỏng vấn và việc tiếp theo | [T072](tasks/T072.md) · [T073](tasks/T073.md) · [T074](tasks/T074.md) |
| 4 | 04/01/2027 | Thông báo không trùng | [T075](tasks/T075.md) · [T076](tasks/T076.md) · [T077](tasks/T077.md) |
| 4 | 05/01/2027 | Nhận xét dự án GitHub | [T078](tasks/T078.md) · [T079](tasks/T079.md) · [T080](tasks/T080.md) |
| 4 | 06/01/2027 | Xem tiến bộ và gửi phản hồi | [T081](tasks/T081.md) · [T082](tasks/T082.md) · [T083](tasks/T083.md) |
| 4 | 07/01/2027 | Hạn mức và chi phí AI | [T084](tasks/T084.md) · [T085](tasks/T085.md) · [T086](tasks/T086.md) |
| 4 | 08/01/2027 | Theo dõi độ sẵn sàng và lỗi | [T087](tasks/T087.md) · [T088](tasks/T088.md) |
| 4 | 09/01/2027 | CI/CD và phục hồi dữ liệu | [T089](tasks/T089.md) · [T090](tasks/T090.md) |
| 4 | 10/01/2027 | Quyết định phạm vi chạy thử | [T091](tasks/T091.md) · [T092](tasks/T092.md) |
| 5 | 11/01/2027 | Ghi âm có sự đồng ý | [T093](tasks/T093.md) · [T094](tasks/T094.md) · [T095](tasks/T095.md) |
| 5 | 12/01/2027 | Xác nhận bản chép trước khi chấm | [T096](tasks/T096.md) · [T097](tasks/T097.md) · [T098](tasks/T098.md) |
| 5 | 13/01/2027 | Quản lý nguồn tin | [T099](tasks/T099.md) · [T100](tasks/T100.md) · [T101](tasks/T101.md) |
| 5 | 14/01/2027 | Tìm và lưu tin tuyển dụng | [T102](tasks/T102.md) · [T103](tasks/T103.md) · [T104](tasks/T104.md) · [T105](tasks/T105.md) |
| 5 | 15/01/2027 | Tạo đơn từ tin và giải thích gợi ý | [T106](tasks/T106.md) · [T107](tasks/T107.md) · [T108](tasks/T108.md) · [T109](tasks/T109.md) · [T110](tasks/T110.md) |
| 5 | 16/01/2027 | Đo hiệu quả tăng tải | [T111](tasks/T111.md) · [T112](tasks/T112.md) · [T113](tasks/T113.md) |
| 5 | 17/01/2027 | Nghiệm thu mở rộng theo nhu cầu | [T114](tasks/T114.md) · [T115](tasks/T115.md) · [T116](tasks/T116.md) |
| 6 | 18/01/2027 | Chọn trường CV để chia sẻ | [T117](tasks/T117.md) · [T118](tasks/T118.md) · [T119](tasks/T119.md) · [T120](tasks/T120.md) · [T121](tasks/T121.md) |
| 6 | 19/01/2027 | Thu hồi quyền xem | [T122](tasks/T122.md) · [T123](tasks/T123.md) · [T124](tasks/T124.md) · [T125](tasks/T125.md) |
| 6 | 20/01/2027 | Góp ý riêng theo trường | [T126](tasks/T126.md) · [T127](tasks/T127.md) · [T128](tasks/T128.md) · [T129](tasks/T129.md) · [T130](tasks/T130.md) |
| 6 | 21/01/2027 | Đánh giá một khu vực thử | [T131](tasks/T131.md) · [T132](tasks/T132.md) · [T133](tasks/T133.md) · [T134](tasks/T134.md) |
| 6 | 22/01/2027 | Cấu hình vùng và nội dung | [T135](tasks/T135.md) · [T136](tasks/T136.md) · [T137](tasks/T137.md) · [T138](tasks/T138.md) · [T139](tasks/T139.md) |
| 6 | 23/01/2027 | Mô phỏng gói quyền lợi và hỗ trợ | [T140](tasks/T140.md) · [T141](tasks/T141.md) · [T142](tasks/T142.md) · [T143](tasks/T143.md) · [T144](tasks/T144.md) · [T145](tasks/T145.md) |
| 6 | 24/01/2027 | Đối chiếu SRS và bàn giao | [T146](tasks/T146.md) · [T147](tasks/T147.md) · [T148](tasks/T148.md) · [T149](tasks/T149.md) |
