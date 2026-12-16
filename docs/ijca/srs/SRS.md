# IT Japanese Career Assistant

**Đặc tả yêu cầu phần mềm, phiên bản 1.0**  
13/12/2026. Bản đề xuất để duyệt. Ngôn ngữ sản phẩm VI và JA.

<a id="pg2"></a>

## Quyết định trước khi xây dựng

Bản đầu cần giúp một ứng viên hoàn tất một lần chuẩn bị hồ sơ. Trải nghiệm cốt lõi bắt đầu từ yêu cầu tuyển dụng và kết thúc khi người dùng xuất được bản CV đã kiểm tra, luyện trả lời và ghi lại lần nộp.

#### Vấn đề cần giải quyết

Một dự án nhóm có thể xuất hiện trong hồ sơ, CV, phần tự giới thiệu và câu trả lời phỏng vấn. Nếu mỗi công cụ tự diễn giải lại, vai trò cá nhân dễ bị phóng đại. Vì vậy, mọi đầu ra phải truy lại cùng dữ kiện đã xác nhận và phiên bản đã dùng.

| Quyết định | Lý do và đánh đổi | Điều kiện xem xét lại |
|---|---|---|
| Khởi đầu với ứng viên | Chỉ phục vụ người tìm việc. Không cho doanh nghiệp sàng lọc người khác bằng điểm luyện tập. | Đánh giá lại mục đích, tác động và quy định trước mọi mô hình B2B tuyển dụng. |
| Một lõi hồ sơ | Lưu dẫn chứng một lần. Khi nguồn thay đổi, phải chỉ ra báo cáo và đề xuất nào đã cũ. | Tách dịch vụ nếu số lượt đọc, quyền sở hữu hoặc tải thay đổi độc lập. |
| Spring Boot chia module | Một người có thể kiểm thử, triển khai và khôi phục một ứng dụng. Chấp nhận các module cùng lịch phát hành. | Đo thời gian chờ worker, số lần sự cố lan rộng và nhu cầu triển khai riêng. |
| Song ngữ từ bản đầu | Nội dung phỏng vấn và giải thích có thể khác ngôn ngữ. Tăng khối lượng kiểm thử và biên tập. | Chỉ thêm ngôn ngữ khi đủ người rà soát và có tỷ lệ sử dụng chứng minh nhu cầu. |

#### Giới hạn khả thi

Với 30 giờ mỗi tuần, tám tuần cho khoảng 240 giờ. Khối lượng P0 ước tính 420–540 giờ cho một người. Mốc tám tuần phù hợp để trình diễn một luồng khép kín bằng dữ liệu giả. Điều kiện nhận người dùng thật và dự toán từng hạng mục nằm ở chương 22.

> **Khuyến nghị đầu tư đầu tiên**  
> Làm trước luồng nhập một JD, đối chiếu một dự án, duyệt một đoạn 自己PR và xuất CV. Kiểm chứng chất lượng bằng các lỗi cụ thể trước khi thêm giọng nói, nguồn việc làm hay cố vấn.

<a id="toc"></a>

## Mục lục

- [01 Giới thiệu và quy ước](#pg5)
- [02 Tầm nhìn và mục tiêu kinh doanh](#pg6)
- [03 Tổng quan và phạm vi sản phẩm](#pg8)
- [04 Các bên liên quan và chân dung người dùng](#pg9)
- [05 Mô tả tổng thể hệ thống](#pg10)
- [06 Vai trò và ma trận phân quyền](#pg12)
- [07 Yêu cầu chức năng](#pg14)
- [08 Đặc tả ca sử dụng](#pg74)
- [09 Quy tắc nghiệp vụ](#pg87)
- [10 Yêu cầu phi chức năng](#pg91)
- [11 Yêu cầu đối với AI](#pg98)
- [12 Quốc tế hóa và bản địa hóa](#pg103)
- [13 Giao diện với hệ thống bên ngoài](#pg105)
- [14 Yêu cầu dữ liệu và từ điển dữ liệu](#pg106)
- [15 Đề xuất kiến trúc hệ thống](#pg112)
- [16 Đề xuất hợp đồng API](#pg117)
- [17 Đặc tả trải nghiệm người dùng](#pg125)
- [18 An toàn thông tin và quyền riêng tư](#pg127)
- [19 Chiến lược kiểm thử](#pg131)
- [20 Triển khai và vận hành](#pg133)
- [21 Quản lý rủi ro](#pg136)
- [22 Lộ trình phát triển](#pg137)
- [23 Ma trận truy vết yêu cầu](#pg139)
- [24 Phát triển và thương mại hóa](#pg144)
- [25 Thuật ngữ, phụ lục và nguồn tham khảo](#pg146)

<a id="figs"></a>

## Danh mục sơ đồ và cách tra cứu

- [01 Bối cảnh hệ thống](#fig1)
- [02 Nhóm tác nhân và ca sử dụng](#fig2)
- [03 Hành trình chuẩn bị một hồ sơ](#fig3)
- [04 Hoạt động nhập và duyệt CV](#fig4)
- [05 Trình tự đánh giá và duyệt CV](#fig5)
- [06 Vòng đời một đơn ứng tuyển](#fig6)
- [07 ERD thu gọn của các dữ liệu cốt lõi](#fig7)
- [08 Kiến trúc module trong một ứng dụng](#fig8)
- [09 Quy trình tạo đề xuất có căn cứ](#fig9)
- [10 Đăng nhập và xoay refresh token](#fig10)
- [11 Xử lý nền và khôi phục sau lỗi](#fig11)
- [12 Triển khai trên một vùng đã phê duyệt](#fig12)
- [13 Kiểm tra và phát hành một thay đổi](#fig13)

#### Đường đọc theo công việc

**Chốt sản phẩm**　[Ch. 2](#pg6)　[Ch. 3](#pg8)　[Ch. 6](#pg12)　[Ch. 22](#pg137)

**Xây backend và AI**　[Ch. 7](#pg14)　[Ch. 9](#pg87)　[Ch. 11](#pg98)　[Ch. 14](#pg106)　[Ch. 15](#pg112)　[Ch. 16](#pg117)

**Thiết kế trải nghiệm**　[Ch. 4](#pg9)　[Ch. 5](#pg10)　[Ch. 8](#pg74)　[Ch. 12](#pg103)　[Ch. 17](#pg125)

**Kiểm thử và vận hành**　[Ch. 10](#pg91)　[Ch. 18](#pg127)　[Ch. 19](#pg131)　[Ch. 20](#pg133)　[Ch. 21](#pg136)　[Ch. 23](#pg139)

Trong bản PDF, mục lục, tên sơ đồ, mã yêu cầu trong ma trận và mã API trên từng phiếu đều có thể bấm. Dùng ô tìm kiếm trong bản HTML để tra cứu theo mã, ưu tiên, thao tác hoặc nội dung.

<a id="pg5"></a>

## 01. Giới thiệu và quy ước

Tài liệu quy định hành vi của ứng dụng web IT Japanese Career Assistant, dữ liệu được phép sử dụng và cách xác minh từng kết quả. Đối tượng đọc gồm chủ sản phẩm, lập trình viên, kiểm thử viên, người vận hành và người rà soát quyền riêng tư.

#### 1.1 Thông tin kiểm soát

| Phiên bản | Ngày | Trạng thái và phạm vi thay đổi |
|---|---|---|
| 1.0 | 13/12/2026 | Phát hành lần đầu để rà soát. Xác lập phạm vi, yêu cầu, tiêu chí chấp nhận, phương án kỹ thuật và lộ trình. Chưa ghi nhận phê duyệt triển khai. |

Mã tài liệu IJCA-SRS. Chủ sở hữu dự kiến là người phụ trách sản phẩm. Một người có thể kiêm phân tích, phát triển và vận hành. Rà soát ngôn ngữ chuyên sâu, bảo mật độc lập và tư vấn theo thị trường là các phụ thuộc cần dự toán.

#### 1.2 Quy ước đọc và quản lý thay đổi

| Lớp thông tin | Cách áp dụng |
|---|---|
| Chương 1–5 | Phạm vi, giả định, tác nhân và kết quả kinh doanh. BIZ định nghĩa giá trị mong đợi. KPI là giả thuyết cần đo. |
| Chương 6–14, 17–18 | Yêu cầu cần nghiệm thu theo giai đoạn. FR quy định hành vi, UC mô tả cách dùng, BR là ràng buộc chung, NFR là ngưỡng kiểm tra. |
| Chương 15–16, 19–22, 24 | Phụ lục thiết kế và kế hoạch. Có thể thay công nghệ nếu duy trì hợp đồng hành vi, quyền, dữ liệu và tiêu chí chất lượng. |
| Chương 23, 25 | Ma trận truy vết, thuật ngữ và căn cứ tham chiếu. AC là tiêu chí chấp nhận, TC là ca kiểm thử. |

Mỗi thay đổi phải ghi người đề xuất, lý do, ID bị ảnh hưởng, cách di trú, cách quay lui và ca kiểm thử. Giữ mã của yêu cầu đã ngừng dùng, ghi mã thay thế. Thay đổi phạm vi phát hành cần cập nhật ma trận trước khi hợp nhất mã.

> **Mức tham chiếu**  
> Cấu trúc tham khảo ISO/IEC/IEEE 29148:2018 [S1] về kỹ thuật yêu cầu. Chưa thực hiện đánh giá sự phù hợp với toàn văn tiêu chuẩn hoặc chứng nhận pháp lý.

<a id="pg6"></a>

## 02. Tầm nhìn và mục tiêu kinh doanh

Giúp ứng viên tự trả lời ba câu hỏi trước khi ứng tuyển. Vị trí này đòi hỏi gì? Phần nào trong hồ sơ chứng minh được điều đó? Việc cần làm tiếp theo là gì?

| Mã | Mục tiêu | Kết quả cần quan sát |
|---|---|---|
| BIZ-01 | Bảo vệ tài khoản và quyền kiểm soát dữ liệu | Ứng viên có thể rút quyền, xuất và yêu cầu xóa dữ liệu mà không cần mua gói. |
| BIZ-02 | Cho phép làm việc bằng hai ngôn ngữ | Ứng viên luyện bằng tiếng Nhật, đọc giải thích bằng tiếng Việt và tiếp tục đúng bước. |
| BIZ-03 | Tư vấn dựa trên hồ sơ có nguồn | Mỗi nhận định về ứng viên truy lại được dữ kiện đã xác nhận hoặc được ghi là chưa rõ. |
| BIZ-04 | Tạo bộ hồ sơ sát vị trí | Ứng viên có thể đối chiếu JD, duyệt thay đổi và xuất đúng phiên bản để tự nộp. |
| BIZ-05 | Cải thiện khả năng trả lời và phối hợp | Người tập nhận phản hồi có dẫn chứng và biết phải thử lại điểm nào. |
| BIZ-06 | Giảm sai sót khi trao đổi với nhà tuyển dụng | Người viết kiểm tra được ngữ cảnh, cách xưng hô, lịch hẹn và các chỗ còn trống. |
| BIZ-07 | Theo sát từng cơ hội | Người dùng tìm lại đúng hồ sơ, mốc thời gian và việc tiếp theo cho từng công ty. |
| BIZ-08 | Biến khoảng trống thành công việc cụ thể | Ứng viên thấy việc ưu tiên, bằng chứng cần bổ sung và tiến độ có thể giải thích. |
| BIZ-09 | Tìm cơ hội và khai thác dự án đúng quyền | Nguồn tin và phạm vi truy cập đều có thể kiểm tra, thu hồi và hết hạn. |
| BIZ-10 | Vận hành có kiểm soát | Người vận hành giới hạn chi phí, giám sát chất lượng và khôi phục dịch vụ khi cần. |

#### 2.1 Đơn vị đo giá trị

Một chu kỳ chuẩn bị hợp lệ có một mục tiêu, ít nhất một dữ kiện xác nhận, một đầu ra đã xem lại và một hành động do người dùng quyết định. Ví dụ, sau khi đọc nhận xét CV, người dùng có thể từ chối gợi ý kém chính xác và vẫn xuất bản đã tự chỉnh.

> **Giới hạn của chỉ số**  
> Số lần gọi mô hình, điểm CV và số lượt chấp nhận gợi ý không đại diện cho khả năng được tuyển. Không tối ưu sản phẩm theo mục tiêu buộc người dùng nhận mọi đề xuất.

<a id="pg7"></a>

### Cách đo hiệu quả trong đợt thử nghiệm

Chọn một nhóm người dùng thử tự nguyện. Đo trong 4 tuần, tối thiểu 50 người đủ điều kiện cho mỗi tỷ lệ. Khi mẫu nhỏ hơn, báo số đếm và mô tả định tính.

| KPI và mục tiêu thử | Tử số và mẫu số | Quyết định nếu không đạt |
|---|---|---|
| Kích hoạt 7 ngày ≥ 50% | Số tài khoản xác minh đã lưu mục tiêu và xuất CV hoặc hoàn tất một lần luyện trong 7 ngày / số tài khoản xác minh đủ 7 ngày quan sát. | Xem bước bỏ dở theo VI và JA, thử giảm số trường trước khi thay đổi mô hình. |
| Thời gian đến kết quả ≤ 20 phút | Trung vị từ khi bắt đầu khai mục tiêu đến lần đầu xem kết quả hợp lệ trong một phiên. Báo riêng tỷ lệ bỏ dở. | Tách thời gian nhập liệu, thời gian chờ và thời gian người dùng kiểm tra nguồn. |
| Hữu ích ≥ 75% | Số phản hồi đạt 4 hoặc 5 trên thang 5 / tổng phản hồi hợp lệ, một phiếu trên mỗi đầu ra. Kèm tỷ lệ trả lời. | Lấy mẫu phản hồi thấp theo loại tác vụ và ngôn ngữ để sửa rubric. |
| Quay lại tuần kế ≥ 25% | Số người đã kích hoạt có hành động có giá trị ngày 8–14 / số người đã kích hoạt đủ thời gian quan sát. | Xem lại việc tiếp theo và lịch nhắc. Không tự bật gửi email. |
| Sai dữ kiện nghiêm trọng = 0 | Số khẳng định cá nhân sai đã xác minh trên mẫu kiểm tra sau phát hành. Ghi cả cỡ mẫu. | Tắt tổ hợp model và prompt liên quan, điều tra, bổ sung ca hồi quy rồi mới mở lại. |

#### Dữ liệu đo tối thiểu

Sự kiện gồm target_saved, source_confirmed, review_viewed, suggestion_decided, cv_exported, interview_finished và application_logged. Mỗi sự kiện có eventId để loại trùng, mã chủ thể giả danh, mốc UTC, locale, loại tác vụ và phiên bản tính năng. Không ghi nội dung CV hoặc hội thoại.

> **Điều kiện dừng thử nghiệm**  
> Một trường hợp lộ chéo hồ sơ, gửi thư ngoài ý muốn hoặc phát hành khẳng định cá nhân bịa đặt đã xác minh là đủ để dừng tính năng liên quan và kích hoạt quy trình sự cố.

<a id="pg8"></a>

## 03. Tổng quan và phạm vi sản phẩm

Website phục vụ người làm IT dùng tiếng Nhật tại Việt Nam hoặc Nhật Bản. Bản đầu chạy trên trình duyệt cho cá nhân trưởng thành. Mở công khai tại mỗi thị trường phụ thuộc đánh giá riêng ở chương 18.

| Giai đoạn | Phạm vi được mở | Phần giữ lại cho giai đoạn sau |
|---|---|---|
| GĐ1 · P0 | Tài khoản, quyền dữ liệu, ba lựa chọn ngôn ngữ VI/JA, hồ sơ, tư vấn theo nguồn, PDF/DOCX đầu vào, CV và PDF đầu ra, JD, phỏng vấn chữ, thư nháp, theo dõi cơ bản và dashboard. | Dùng mẫu và prompt ghim sẵn. Quản lý cấu hình qua quy trình phát hành có kiểm tra, chưa mở giao diện quản trị nâng cao. |
| GĐ2 · P1 | Bản tài liệu Nhật chuyên biệt, xuất DOCX, hội thoại xuyên phiên, lộ trình, giao tiếp IT, phân tích dự án, lịch nhắc, thống kê sâu và quản trị. | Chưa thu âm, chưa khai thác nguồn tin tuyển dụng bên ngoài. Mở sau khi qua bài kiểm tra vận hành. |
| GĐ3 · P1 | Thử giọng nói khi có đồng ý riêng. Bổ sung nguồn tin có giấy phép, tìm, lưu và gợi ý việc. Mở rộng worker khi cần. | Không bắt buộc tách dịch vụ nếu vẫn đáp ứng ngưỡng. |
| GĐ4 · P2 | Cố vấn chỉ xem bản chụp, thử nghiệm quyền lợi trả phí và thị trường mới sau khi đánh giá địa phương. | Thanh toán, quốc gia và ngôn ngữ mới cần đặc tả riêng trước phát hành. |

#### 3.1 Ngoài phạm vi

Không xây khóa học tiếng Nhật phổ thông, học từ vựng, flashcard, bài kiểm tra từ vựng, dịch vụ săn đầu người, chấm điểm tuyển dụng, tự gửi thư hay tự nộp đơn. Không thu thập tin trái phép, không mở kho mã riêng bằng mật khẩu và không chạy mã người dùng.

#### 3.2 Giảm chức năng trùng

Một kho dữ kiện dùng chung cho trợ lý, CV, email và phỏng vấn. Một bộ đối chiếu JD dùng cho đánh giá và gợi ý việc. Phỏng vấn và mô phỏng dùng chung bộ quản lý lượt nhưng khác kịch bản, tiêu chí và mục tiêu. Dashboard đọc báo cáo có sẵn, chỉ gọi AI khi người dùng chủ động yêu cầu.

<a id="pg9"></a>

## 04. Các bên liên quan và chân dung người dùng

Các chân dung dưới đây là giả thuyết thiết kế. Khi thử nghiệm, cần kiểm tra khả năng hiểu câu hỏi, độ chính xác của phần đóng góp và thời gian hoàn thành trên cả hai giao diện.

| Chân dung giả định | Công việc cần hoàn thành | Điểm dễ sai và phép thử |
|---|---|---|
| Sinh viên tìm thực tập Backend, tự khai N4 | Dùng một dự án nhóm để tạo CV, trả lời bằng tiếng Nhật và đọc góp ý tiếng Việt. | Không biến dự án thành việc làm, không biến “đang chờ N3” thành chứng chỉ. Thử UC-007 đến UC-012. |
| Fresher QA chuyển hướng từ Frontend | Chọn đúng loại kiểm thử, nhận diện công việc đã có minh chứng và lên kế hoạch bổ sung. | Tách đã làm, đã học và chưa có dữ kiện. Đổi mục tiêu phải đánh dấu báo cáo cũ. |
| Junior hoặc Middle làm tại doanh nghiệp Nhật | Soạn thư xin đổi lịch, giải thích lỗi và rủi ro với quản lý. | Sai giờ hẹn hoặc mức lịch sự. Kiểm cả giờ Tokyo và Việt Nam, vai người nhận và nội dung không được tự thêm. |
| Senior, BrSE hoặc PM đang chuyển việc | Mô tả tác động dự án, ra quyết định kỹ thuật và giao tiếp với khách hàng. | Không lộ tên khách hàng, dữ liệu nội bộ hoặc suy diễn thành tích nhóm thành cá nhân. |

#### 4.1 Trách nhiệm và lợi ích

- **Ứng viên**　Cung cấp dữ kiện, chọn mục tiêu và phạm vi dùng, duyệt đầu ra, quyết định hành động bên ngoài.
- **Chủ sản phẩm**　Chốt phạm vi, mức chi, tiêu chí phát hành và nội dung thông báo cho từng thị trường.
- **Người phát triển**　Chịu trách nhiệm API, dữ liệu, kiểm thử, vận hành, phản hồi sự cố và khả năng quay lui.
- **Người rà soát**　Kiểm mẫu tiếng Nhật, quyền riêng tư và an toàn bằng dữ liệu giả hoặc dữ liệu đã được phép chia sẻ.
- **Bên cung cấp**　AI, lưu trữ, email, GitHub và nguồn việc làm chỉ nhận dữ liệu theo hợp đồng tích hợp. Nhà tuyển dụng không có tài khoản đặc quyền.

<a id="pg10"></a>

## 05. Mô tả tổng thể hệ thống

### Ranh giới và giả định hệ thống

<a id="fig1"></a>

![Hình 1](diagrams/D01.svg)

Hình 01 Bối cảnh hệ thống. Đường nét đứt thể hiện tích hợp mở sau. Trình duyệt chỉ truy cập tài nguyên qua API đã kiểm quyền.

#### 5.2 Giả định cần xác nhận

| Mã | Giả định để thiết kế | Nếu thay đổi |
|---|---|---|
| AS-01 | Một tài khoản cá nhân là một phạm vi dữ liệu. Đợt đầu phục vụ người từ 18 tuổi tự khai. | Thiết kế riêng cho người chưa thành niên hoặc tổ chức trước khi mở phạm vi. |
| AS-02 | Có dịch vụ gửi thư giao dịch và AI đáp ứng điều kiện xử lý tại thị trường mục tiêu. | Tắt tích hợp không đạt. Duy trì các luồng thủ công và dữ liệu thử. |
| AS-03 | Tài liệu đầu vào có lớp chữ hoặc được người dùng dán lại. Không cần OCR trong GĐ1. | Nếu tỷ lệ PDF ảnh cao, đo lỗi nhận dạng chữ Nhật và chi phí trước khi thêm OCR. |
| AS-04 | Mỗi lần đánh giá gắn một mục tiêu. Người dùng có thể đổi mục tiêu giữa các lần đánh giá. | Nếu cần nhiều mục tiêu song song, mở danh sách hồ sơ mục tiêu và bộ lọc riêng. |

<a id="pg11"></a>

### Từ mục tiêu đến lần nộp hồ sơ

<a id="fig3"></a>

![Hình 3](diagrams/D03.svg)

Hình 03 Hành trình chuẩn bị một hồ sơ. Ứng viên có thể luyện trước khi nộp. Chỉ người dùng mới ghi nhận việc nộp đã diễn ra.

#### Danh mục vị trí khởi tạo

Backend Developer, Frontend Developer, Full-stack Developer, Mobile Developer, Software Engineer, QA/QC, DevOps Engineer, Cloud Engineer, Data Engineer, AI/ML Engineer, Business Analyst, BrSE, IT Communicator, System Engineer và Project Manager.

Chọn một cấp độ Intern, Fresher, Junior, Middle hoặc Senior. Đây là mục tiêu tự khai. Mức tiếng Nhật NONE hoặc N5–N1 dùng để điều chỉnh cách diễn đạt. Chứng chỉ đã thi, đang chờ kết quả và đã đạt phải được quản lý riêng.

#### Điều kiện trước từng tác vụ

Màn hình đầu cho biết mục tiêu, dữ liệu nào sẽ đọc, phần gửi ra ngoài, ngôn ngữ, chi phí dự kiến theo lượt, hình thức kết quả và cách hủy. Nếu chưa chọn mục tiêu, đưa người dùng về đúng trường còn thiếu rồi trả họ về tác vụ đang làm.

<a id="pg12"></a>

## 06. Vai trò và ma trận phân quyền

### Ai được thao tác trên dữ liệu nào?

Mặc định từ chối. Quyền được xét theo vai trò, chủ sở hữu, trạng thái tài khoản, phiên bản tài nguyên, mục đích và thời hạn. Dấu “—” nghĩa là không được phép. Người vận hành cần tài khoản ứng viên riêng nếu muốn dùng chức năng cá nhân.

| Tài nguyên hoặc hành động | Khách | Ứng viên | Premium | Admin | Super Admin | Cố vấn |
|---|---|---|---|---|---|---|
| Đổi giao diện | Máy | Riêng | Riêng | Riêng | Riêng | Riêng |
| Đăng ký và khôi phục | Có | Có | Có | Có | Có | Có |
| Hồ sơ, mục tiêu và tài liệu | — | CRUD | CRUD | — | — | Xem phần |
| AI, JD, CV, thư, phỏng vấn | — | Riêng | Riêng | — | — | — |
| Kế hoạch, mô phỏng, GitHub | — | Riêng | Riêng | — | — | — |
| Theo dõi, lịch, dashboard | — | Riêng | Riêng | — | — | — |
| Tìm và lưu cơ hội | — | Riêng | Riêng | — | — | — |
| Quyền AI, xuất và xóa | — | Riêng | Riêng | — | — | — |
| Cấp hoặc rút chia sẻ | — | Riêng | Riêng | — | — | — |
| Góp ý bản chụp được cấp | — | Đọc | Đọc | — | — | Góp ý |
| Phiếu hỗ trợ | — | Riêng | Riêng | Xử lý | Xử lý | — |
| Khóa tài khoản ứng viên | — | — | — | Có ĐK | Có ĐK | — |
| Danh mục và nguồn tin | — | — | — | Có ĐK | Có ĐK | — |
| Đọc chỉ số và audit đã lọc | — | — | — | Có ĐK | Có ĐK | — |
| Cấp vai trò, phát hành prompt, sửa trần | — | — | — | — | Có ĐK | — |

CRUD chỉ áp dụng tài nguyên của mình theo vòng đời. Xóa dữ kiện có liên kết cần quy trình xử lý phụ thuộc. “Xem phần” và “Góp ý” yêu cầu quyền chia sẻ cụ thể. “Có ĐK” yêu cầu MFA, quyền chi tiết và điều kiện ở từng FR.

> **Giới hạn của gói trả phí**  
> Premium chỉ đổi hạn mức hoặc quyền lợi tính năng đã thương mại hóa. Cả gói miễn phí và trả phí đều được xuất dữ liệu cá nhân, rút quyền, khiếu nại và yêu cầu xóa.

<a id="pg13"></a>

### Thực thi quyền và phân tách nhiệm vụ

<a id="fig2"></a>

![Hình 2](diagrams/D02.svg)

Hình 02 Nhóm tác nhân và ca sử dụng. Sơ đồ nhóm các mục đích chính. Các thao tác chi tiết, điều kiện và nhánh lỗi nằm ở chương 7 và 8.

- **Tài nguyên cá nhân**　Luôn ràng buộc owner_id và trạng thái hiệu lực ở truy vấn. Lặp lại kiểm tra trên tệp, lịch sử, bản ghi liên kết và kết quả tác vụ nền.
- **Công việc nền**　Worker lấy jobId, đọc lại quyền của chủ thể bằng danh tính dịch vụ giới hạn. Không mượn JWT đã hết hạn hoặc tin ID trong nội dung AI.
- **Vận hành một người**　GĐ1 quản lý cấu hình có phiên bản qua quy trình triển khai và MFA. GĐ2 mở giao diện với quyền tách biệt. Không giả định có hai người phê duyệt khi chỉ có một người.
- **Khẩn cấp**　Nếu có sự cố, ưu tiên cô lập truy cập, tắt chức năng và điều tra metadata. Không có chức năng giả danh ứng viên. Ghi lý do, thời điểm, đối tượng và kết quả thay đổi quyền.

<a id="pg14"></a>

## 07. Yêu cầu chức năng

### Danh mục yêu cầu chức năng

Mỗi phiếu có một mục tiêu kinh doanh chính, một ca sử dụng, điều kiện đầu vào, quy tắc, API đề xuất và hai cặp AC/TC. Dấu ? ở cuối tham số chỉ trường tùy chọn. Mã P0 là bắt buộc để nhận người thử thật, P1 mở khi đạt điều kiện kế tiếp, P2 cần quyết định đầu tư mới.

| Nhóm | Chức năng | GĐ1 | GĐ2 | GĐ3 | GĐ4 | Tất cả |
|---|---|---|---|---|---|---|
| [AUTH](#FR-AUTH-001) | Tài khoản và phiên | 7 | 0 | 0 | 0 | 7 |
| [DATA](#FR-DATA-001) | Quyền dữ liệu | 2 | 0 | 0 | 0 | 2 |
| [LANG](#FR-LANG-001) | Ngôn ngữ | 1 | 0 | 0 | 0 | 1 |
| [PRO](#FR-PRO-001) | Hồ sơ nghề nghiệp | 2 | 0 | 0 | 0 | 2 |
| [AI](#FR-AI-001) | Trợ lý cá nhân | 3 | 1 | 0 | 0 | 4 |
| [CV](#FR-CV-001) | Biên soạn và rà soát CV | 7 | 1 | 0 | 0 | 8 |
| [JD](#FR-JD-001) | Phân tích tin tuyển dụng | 2 | 0 | 0 | 0 | 2 |
| [INT](#FR-INT-001) | Phỏng vấn mô phỏng | 3 | 0 | 1 | 0 | 4 |
| [MAIL](#FR-MAIL-001) | Thư tuyển dụng | 2 | 0 | 0 | 0 | 2 |
| [GAP](#FR-GAP-001) | Lộ trình cải thiện | 0 | 2 | 0 | 0 | 2 |
| [SIM](#FR-SIM-001) | Giao tiếp công việc | 0 | 2 | 0 | 0 | 2 |
| [APP](#FR-APP-001) | Theo dõi ứng tuyển | 2 | 2 | 0 | 0 | 4 |
| [GIT](#FR-GIT-001) | Portfolio và GitHub | 0 | 1 | 0 | 0 | 1 |
| [DASH](#FR-DASH-001) | Tổng quan và thống kê | 1 | 1 | 0 | 0 | 2 |
| [JOB](#FR-JOB-001) | Khám phá việc làm | 0 | 0 | 4 | 0 | 4 |
| [NTF](#FR-NTF-001) | Thông báo | 0 | 2 | 0 | 0 | 2 |
| [ADM](#FR-ADM-001) | Quản trị | 0 | 5 | 0 | 0 | 5 |
| [OPS](#FR-OPS-001) | Vận hành và hạn mức | 1 | 2 | 0 | 0 | 3 |
| [SHR](#FR-SHR-001) | Chia sẻ với cố vấn | 0 | 0 | 0 | 2 | 2 |
| Tổng | Yêu cầu chức năng | 33 | 19 | 5 | 2 | 59 |

Các yêu cầu DATA, LANG, OPS và SHR làm rõ quyền riêng tư, xử lý song ngữ, chi phí và chia sẻ. Với chức năng AI, BR-005, BR-006, BR-007, BR-009, BR-012, BR-023 và BR-029 áp dụng kể cả khi phiếu chỉ nêu quy tắc đặc thù.

<a id="FR-AUTH-001"></a>

### FR-AUTH-001 — Đăng ký bằng email

Tài khoản và phiên     /     GĐ1     /     P0

Tạo tài khoản chờ xác minh và gửi liên kết bằng ngôn ngữ đã chọn.

- **Mục tiêu**　BIZ-01 Bảo vệ tài khoản và quyền kiểm soát dữ liệu
- **Tác nhân**　Khách
- **Kích hoạt**　Chọn Đăng ký
- **Điều kiện trước**　Khách chấp nhận phiên bản điều khoản hiện hành.
- **Dữ liệu vào**　email, password, locale, termsVersion
- **Luồng chính**　Chuẩn hóa email → băm mật khẩu → lưu trạng thái PENDING và yêu cầu gửi.
- **Thay thế**　Đã đăng ký thì trả cùng thông báo chung, giữ mật khẩu cũ.
- **Ngoại lệ**　Dịch vụ thư gián đoạn thì giữ sự kiện để gửi lại có giới hạn.
- **Ràng buộc**　Email tối đa 254 ký tự, mật khẩu 12–128 ký tự, locale vi hoặc ja.
- **Phân quyền**　Chỉ dùng đường dẫn công khai, giới hạn theo IP và định danh đã băm.
- **Đầu ra**　202, hướng dẫn kiểm tra hộp thư
- **Điều kiện sau**　Tối đa một tài khoản cho một email chuẩn hóa.
- **Phụ thuộc**　Kho tài khoản, outbox, email

[UC-001](#UC-001)　[BR-001](#BR-001)　[BR-002](#BR-002)　[BR-011](#BR-011)　[AUX-001](#AUX-001)

[API-001](#API-001)　`POST   /api/v1/accounts`

#### Tiêu chí nghiệm thu

<a id="AC-001"></a>

**AC-001 / TC-001**　Given Email mới, giao diện ja. When đăng ký hợp lệ. Then nhận hướng dẫn tiếng Nhật, tài khoản vẫn PENDING.

<a id="AC-002"></a>

**AC-002 / TC-002**　Given email đã tồn tại. When đăng ký lần nữa. Then vẫn trả 202, không tạo bản ghi thứ hai.

<a id="FR-AUTH-002"></a>

### FR-AUTH-002 — Xác minh địa chỉ email

Tài khoản và phiên     /     GĐ1     /     P0

Kích hoạt một lần sau khi người nhận chứng minh quyền kiểm soát hộp thư.

- **Mục tiêu**　BIZ-01 Bảo vệ tài khoản và quyền kiểm soát dữ liệu
- **Tác nhân**　Người có mã
- **Kích hoạt**　Mở liên kết rồi bấm xác nhận
- **Điều kiện trước**　Có mã xác minh đã cấp.
- **Dữ liệu vào**　token
- **Luồng chính**　Kiểm tra băm và mục đích → khóa bản ghi → chuyển PENDING sang ACTIVE → hủy mã.
- **Thay thế**　Khách yêu cầu gửi lại qua giao diện, mã trước bị thu hồi.
- **Ngoại lệ**　Mã sai hoặc hết hạn trả 410, mở đường dẫn cấp lại.
- **Ràng buộc**　Không tiêu thụ mã bằng GET, kiểm tra hạn bằng đồng hồ máy chủ.
- **Phân quyền**　Mã một lần chỉ có hiệu lực với đúng mục đích và tài khoản phát hành.
- **Đầu ra**　200, trạng thái ACTIVE
- **Điều kiện sau**　Người dùng có thể đăng nhập, chưa tự tạo phiên.
- **Phụ thuộc**　Dịch vụ mã dùng một lần

[UC-001](#UC-001)　[BR-001](#BR-001)　[BR-002](#BR-002)

[API-002](#API-002)　`POST   /api/v1/verifications`

#### Tiêu chí nghiệm thu

<a id="AC-003"></a>

**AC-003 / TC-003**　Given Mã còn 1 phút. When xác nhận. Then một tài khoản chuyển ACTIVE.

<a id="AC-004"></a>

**AC-004 / TC-004**　Given mã đã dùng. When gửi lại bằng khóa mới. Then 410 và không phát token đăng nhập.

<a id="FR-AUTH-003"></a>

### FR-AUTH-003 — Đăng nhập và xác thực quản trị

Tài khoản và phiên     /     GĐ1     /     P0

Cấp phiên khi thông tin xác thực và yếu tố bổ sung bắt buộc đều hợp lệ.

- **Mục tiêu**　BIZ-01 Bảo vệ tài khoản và quyền kiểm soát dữ liệu
- **Tác nhân**　Khách
- **Kích hoạt**　Bấm Đăng nhập
- **Điều kiện trước**　Tài khoản ACTIVE.
- **Dữ liệu vào**　email, password, otp?
- **Luồng chính**　Kiểm tra giới hạn → so khớp mật khẩu → kiểm MFA nếu có quyền quản trị → phát JWT và cookie.
- **Thay thế**　Tài khoản chưa xác minh có mật khẩu đúng được hướng dẫn cấp lại mã.
- **Ngoại lệ**　Sai thông tin trả 401 chung. Chạm ngưỡng thì 429 kèm Retry-After.
- **Ràng buộc**　Không nhận vai trò từ trình duyệt. OTP quản trị dùng một lần, sáu chữ số.
- **Phân quyền**　Chỉ dùng đường dẫn công khai, giới hạn theo IP và định danh đã băm.
- **Đầu ra**　200, accessToken, thời hạn và cookie HttpOnly
- **Điều kiện sau**　Tạo sessionId gắn thiết bị và thời điểm hết hạn.
- **Phụ thuộc**　Kho danh tính, ký JWT, MFA

[UC-002](#UC-002)　[BR-001](#BR-001)　[BR-003](#BR-003)　[BR-020](#BR-020)

[API-003](#API-003)　`POST   /api/v1/sessions`

#### Tiêu chí nghiệm thu

<a id="AC-005"></a>

**AC-005 / TC-005**　Given Tài khoản ứng viên ACTIVE. When đăng nhập đúng. Then JWT có sid và hiệu lực 600 giây.

<a id="AC-006"></a>

**AC-006 / TC-006**　Given tài khoản quản trị. When bỏ qua OTP. Then không cấp token hay cookie.

<a id="FR-AUTH-004"></a>

### FR-AUTH-004 — Gia hạn và phát hiện dùng lại

Tài khoản và phiên     /     GĐ1     /     P0

Duy trì phiên hợp lệ mà không để refresh token cũ còn tác dụng.

- **Mục tiêu**　BIZ-01 Bảo vệ tài khoản và quyền kiểm soát dữ liệu
- **Tác nhân**　Chủ phiên
- **Kích hoạt**　JWT gần hết hạn
- **Điều kiện trước**　Cookie còn trong giới hạn 30 ngày.
- **Dữ liệu vào**　Không có nội dung yêu cầu. Dùng thông tin phiên hoặc ID trên đường dẫn.
- **Luồng chính**　Kiểm tra cookie và CSRF → khóa họ phiên → thay băm → trả cặp mới.
- **Thay thế**　Nhiều tab phối hợp chỉ cho một lần làm mới đang chạy.
- **Ngoại lệ**　Phát hiện mã cũ bị dùng lại thì 401, thu hồi họ phiên và cảnh báo.
- **Ràng buộc**　Kiểm tra phiên có bị khóa và hạn tuyệt đối, không kéo dài quá 30 ngày.
- **Phân quyền**　Xác thực refresh cookie, kiểm tra Origin, CSRF và trạng thái họ phiên.
- **Đầu ra**　200, JWT mới và cookie thay thế
- **Điều kiện sau**　Mã trước không thể dùng cho lượt kế tiếp.
- **Phụ thuộc**　Kho họ phiên, bộ ký JWT

[UC-002](#UC-002)　[BR-003](#BR-003)　[BR-023](#BR-023)

[API-004](#API-004)　`POST   /api/v1/sessions/refresh`

#### Tiêu chí nghiệm thu

<a id="AC-007"></a>

**AC-007 / TC-007**　Given Refresh R1 hợp lệ. When đổi một lần. Then chỉ R2 còn hiệu lực.

<a id="AC-008"></a>

**AC-008 / TC-008**　Given đã cấp R2. When dùng R1 lần nữa. Then 401 và R2 bị thu hồi.

<a id="FR-AUTH-005"></a>

### FR-AUTH-005 — Xem và thu hồi phiên

Tài khoản và phiên     /     GĐ1     /     P0

Cho phép xem thiết bị, lần hoạt động gần nhất và đăng xuất từ xa hoặc ngay trên máy.

- **Mục tiêu**　BIZ-01 Bảo vệ tài khoản và quyền kiểm soát dữ liệu
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn phiên và xác nhận
- **Điều kiện trước**　Có phiên hiện tại hợp lệ.
- **Dữ liệu vào**　Không có nội dung yêu cầu. Dùng thông tin phiên hoặc ID trên đường dẫn.
- **Luồng chính**　Liệt kê phiên của chính chủ → xác nhận id → thu hồi sid và refresh → xóa cookie nếu là máy hiện tại.
- **Thay thế**　Chọn tất cả để thu hồi toàn bộ các phiên của mình.
- **Ngoại lệ**　ID của chủ khác trả 404, không thay đổi phiên đó.
- **Ràng buộc**　id là UUID của phiên hoặc từ khóa all.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　204, không có nội dung
- **Điều kiện sau**　Yêu cầu tiếp theo từ sid đã thu hồi bị chặn.
- **Phụ thuộc**　Danh sách phiên, kiểm tra sid

[UC-002](#UC-002)　[BR-003](#BR-003)　[BR-004](#BR-004)　[AUX-002](#AUX-002)

[API-005](#API-005)　`DELETE   /api/v1/sessions/{id}`

#### Tiêu chí nghiệm thu

<a id="AC-009"></a>

**AC-009 / TC-009**　Given Hai máy A và B. When từ A thu hồi B. Then B nhận 401, A vẫn dùng được.

<a id="AC-010"></a>

**AC-010 / TC-010**　Given phiên thuộc người khác. When gửi id đó. Then 404 và phiên kia còn hiệu lực.

<a id="FR-AUTH-006"></a>

### FR-AUTH-006 — Yêu cầu đặt lại mật khẩu

Tài khoản và phiên     /     GĐ1     /     P0

Gửi liên kết phục hồi qua kênh đã xác minh mà không tiết lộ tài khoản.

- **Mục tiêu**　BIZ-01 Bảo vệ tài khoản và quyền kiểm soát dữ liệu
- **Tác nhân**　Khách
- **Kích hoạt**　Chọn Quên mật khẩu
- **Điều kiện trước**　Người dùng nhập email.
- **Dữ liệu vào**　email, locale
- **Luồng chính**　Chuẩn hóa email → nếu đủ điều kiện thì phát mã 15 phút → trả thông báo chung.
- **Thay thế**　Người đang đăng nhập có thể đi qua cùng luồng để đổi mật khẩu.
- **Ngoại lệ**　Vượt 3 lần trong 15 phút cho một định danh thì 429.
- **Ràng buộc**　Email đúng cú pháp. Hạn mức áp dụng cả định danh chưa tồn tại.
- **Phân quyền**　Chỉ dùng đường dẫn công khai, giới hạn theo IP và định danh đã băm.
- **Đầu ra**　202, lời nhắc chung
- **Điều kiện sau**　Chưa thay đổi mật khẩu hay trạng thái phiên.
- **Phụ thuộc**　Email giao dịch, giới hạn tần suất

[UC-001](#UC-001)　[BR-001](#BR-001)　[BR-002](#BR-002)　[BR-003](#BR-003)

[API-006](#API-006)　`POST   /api/v1/password-resets`

#### Tiêu chí nghiệm thu

<a id="AC-011"></a>

**AC-011 / TC-011**　Given Email đã xác minh. When yêu cầu khôi phục. Then thư có liên kết dùng một lần.

<a id="AC-012"></a>

**AC-012 / TC-012**　Given email chưa tồn tại. When yêu cầu khôi phục. Then cùng nội dung 202, không tạo tài khoản.

<a id="FR-AUTH-007"></a>

### FR-AUTH-007 — Đặt mật khẩu mới

Tài khoản và phiên     /     GĐ1     /     P0

Thay mật khẩu bằng mã khôi phục và vô hiệu hóa mọi phiên trước đó.

- **Mục tiêu**　BIZ-01 Bảo vệ tài khoản và quyền kiểm soát dữ liệu
- **Tác nhân**　Người có mã
- **Kích hoạt**　Gửi biểu mẫu đặt lại
- **Điều kiện trước**　Có mã đúng mục đích.
- **Dữ liệu vào**　token, password
- **Luồng chính**　Khóa mã → kiểm tra hạn → lưu băm mới → thu hồi các phiên → gửi thông báo an ninh.
- **Thay thế**　Nếu mật khẩu không hợp lệ, cho nhập lại khi mã còn hạn.
- **Ngoại lệ**　Hai yêu cầu tranh chấp chỉ một lần ghi thành công, lượt còn lại 410.
- **Ràng buộc**　Mật khẩu dài 12–128 ký tự, không trùng mật khẩu hiện tại.
- **Phân quyền**　Mã một lần chỉ có hiệu lực với đúng mục đích và tài khoản phát hành.
- **Đầu ra**　204
- **Điều kiện sau**　Lần truy cập sau yêu cầu đăng nhập mới.
- **Phụ thuộc**　Kho mã, danh tính, dịch vụ phiên

[UC-001](#UC-001)　[BR-002](#BR-002)　[BR-003](#BR-003)

[API-007](#API-007)　`POST   /api/v1/password-resets/confirm`

#### Tiêu chí nghiệm thu

<a id="AC-013"></a>

**AC-013 / TC-013**　Given Hai phiên đang hoạt động. When đặt lại thành công. Then cả hai phiên cũ nhận 401.

<a id="AC-014"></a>

**AC-014 / TC-014**　Given mã đã quá 15 phút. When đổi mật khẩu. Then 410 và băm mật khẩu không đổi.

<a id="FR-DATA-001"></a>

### FR-DATA-001 — Cấp và rút quyền dùng dữ liệu

Quyền dữ liệu     /     GĐ1     /     P0

Cho chọn nguồn, mục đích và nhà cung cấp cụ thể trước khi dùng AI.

- **Mục tiêu**　BIZ-01 Bảo vệ tài khoản và quyền kiểm soát dữ liệu
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Xác nhận hoặc tắt quyền
- **Điều kiện trước**　Đã xem phạm vi xử lý và chính sách.
- **Dữ liệu vào**　sources, purpose, provider, decision, policyVersion
- **Luồng chính**　Kiểm tra chủ sở hữu → ghi quyết định có thời điểm → cập nhật phiên bản quyền → báo cho tác vụ liên quan.
- **Thay thế**　Từ chối AI vẫn có thể viết CV, lưu hồ sơ và theo dõi thủ công.
- **Ngoại lệ**　Nguồn không thuộc chủ thể trả 404. Nhà cung cấp không được phép trả 422.
- **Ràng buộc**　Danh sách nguồn không rỗng, decision là GRANT hoặc REVOKE, không chọn mặc định.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, grantId và revision
- **Điều kiện sau**　Mọi lần đọc, gửi và công bố dùng quyền hiện hành.
- **Phụ thuộc**　Kho quyền, bộ điều phối AI

[UC-003](#UC-003)　[BR-004](#BR-004)　[BR-006](#BR-006)　[BR-033](#BR-033)　[AUX-003](#AUX-003)　[AUX-030](#AUX-030)

[API-008](#API-008)　`PUT   /api/v1/me/grants/{id}`

#### Tiêu chí nghiệm thu

<a id="AC-015"></a>

**AC-015 / TC-015**　Given Quyền cho CV A. When cho phép review A. Then tác vụ được đọc A theo đúng mục đích.

<a id="AC-016"></a>

**AC-016 / TC-016**　Given tác vụ đã gửi ra ngoài. When rút quyền trước khi có kết quả. Then ẩn kết quả trả muộn và không gửi thêm dữ liệu.

<a id="FR-DATA-002"></a>

### FR-DATA-002 — Truy cập, chỉnh lý và xóa dữ liệu

Quyền dữ liệu     /     GĐ1     /     P0

Tiếp nhận yêu cầu quyền riêng tư, theo dõi trạng thái và cung cấp bản xuất riêng.

- **Mục tiêu**　BIZ-01 Bảo vệ tài khoản và quyền kiểm soát dữ liệu
- **Tác nhân**　Chủ tài khoản
- **Kích hoạt**　Chọn loại yêu cầu và xác nhận
- **Điều kiện trước**　Đã xác thực lại.
- **Dữ liệu vào**　kind, scope, reason?
- **Luồng chính**　Cấp mã → xác định phạm vi → xử lý hoặc chuyển xem xét → thông báo kết quả và cách phản hồi.
- **Thay thế**　Sửa hồ sơ tại nguồn. Yêu cầu hạn chế hoặc phản đối được ghi nhận và tạm dừng xử lý liên quan.
- **Ngoại lệ**　Có nghĩa vụ giữ thì tách phần giữ, khóa sử dụng, nêu lý do và hạn xem xét lại.
- **Ràng buộc**　kind thuộc EXPORT, CORRECT, DELETE, RESTRICT, OBJECT. Xóa toàn tài khoản cần bước xác nhận riêng.
- **Phân quyền**　Chỉ chính chủ, yêu cầu xác thực lại trong 5 phút, không cho quản trị giả danh.
- **Đầu ra**　202, requestId, trạng thái và hạn phản hồi
- **Điều kiện sau**　Xuất ZIP có hạn hoặc chứng từ thực thi yêu cầu. Xóa đã xác nhận chặn truy cập ngay.
- **Phụ thuộc**　Sổ yêu cầu, worker dọn dữ liệu, kho riêng

[UC-003](#UC-003)　[BR-004](#BR-004)　[BR-006](#BR-006)　[BR-024](#BR-024)　[AUX-004](#AUX-004)

[API-009](#API-009)　`POST   /api/v1/me/privacy-requests`

#### Tiêu chí nghiệm thu

<a id="AC-017"></a>

**AC-017 / TC-017**　Given Chọn xuất dữ liệu cá nhân. When hoàn tất xuất. Then gói có dữ liệu và tệp của chính chủ, không có secret.

<a id="AC-018"></a>

**AC-018 / TC-018**　Given phiên chưa xác thực lại. When yêu cầu xóa. Then 403 và tài khoản vẫn hoạt động.

<a id="FR-LANG-001"></a>

### FR-LANG-001 — Đổi ngôn ngữ và múi giờ

Ngôn ngữ     /     GĐ1     /     P0

Lưu riêng ngôn ngữ giao diện, tác vụ, phản hồi và múi giờ cho các lần truy cập.

- **Mục tiêu**　BIZ-02 Cho phép làm việc bằng hai ngôn ngữ
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Đổi tùy chọn tại bất kỳ màn hình nào
- **Điều kiện trước**　Đang ở trang có thể chứa bản nháp.
- **Dữ liệu vào**　uiLang, taskLang, feedbackLang, zone
- **Luồng chính**　Giữ dữ liệu nhập và vị trí → tải gói dịch → đổi nhãn → lưu cấu hình → khôi phục tiêu điểm.
- **Thay thế**　Khách đổi giao diện ngay, lưu trên máy. Chỉ đồng bộ lên tài khoản khi lựa chọn.
- **Ngoại lệ**　Gói dịch lỗi thì giữ giao diện cũ, báo thử lại, không hủy tác vụ.
- **Ràng buộc**　Mỗi ngôn ngữ là vi hoặc ja, zone phải là múi giờ IANA hợp lệ.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, bộ tùy chọn mới
- **Điều kiện sau**　Tác vụ cũ giữ bộ ngôn ngữ tại lúc tạo.
- **Phụ thuộc**　Kho bản dịch, cấu hình cá nhân

[UC-004](#UC-004)　[BR-009](#BR-009)　[BR-015](#BR-015)　[BR-030](#BR-030)　[AUX-005](#AUX-005)

[API-010](#API-010)　`PUT   /api/v1/me/preferences`

#### Tiêu chí nghiệm thu

<a id="AC-019"></a>

**AC-019 / TC-019**　Given Đang trả lời bằng JA và nhận xét VI. When đổi UI từ VI sang JA. Then giữ câu trả lời và ngôn ngữ báo cáo VI.

<a id="AC-020"></a>

**AC-020 / TC-020**　Given mất mạng khi tải gói. When đổi UI. Then không mất bản nháp và chưa ghi đè tùy chọn.

<a id="FR-PRO-001"></a>

### FR-PRO-001 — Xác định mục tiêu ứng tuyển

Hồ sơ nghề nghiệp     /     GĐ1     /     P0

Thu thập bốn thông tin bắt buộc và dùng chúng làm ngữ cảnh chọn tiêu chí.

- **Mục tiêu**　BIZ-03 Tư vấn dựa trên hồ sơ có nguồn
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Hoàn thành hướng dẫn đầu tiên hoặc đổi mục tiêu
- **Điều kiện trước**　Đã đăng nhập.
- **Dữ liệu vào**　roleCode, level, japaneseLevel, goal
- **Luồng chính**　Hỏi vị trí → cấp độ → mức tiếng Nhật → mục tiêu → hiện tóm tắt → xác nhận.
- **Thay thế**　Cho bỏ qua để tiếp tục nhập thủ công, không mở tính năng đánh giá cá nhân.
- **Ngoại lệ**　Thiếu trường khi lưu trả 422 kèm danh sách trường.
- **Ràng buộc**　Vị trí đang hoạt động, cấp độ Intern đến Senior, mức tự khai NONE hoặc N5–N1, mục tiêu 5–500 ký tự.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, targetId và revision
- **Điều kiện sau**　Bản đánh giá mới dùng đúng mục tiêu đã chọn.
- **Phụ thuộc**　Danh mục vị trí và cấp độ

[UC-005](#UC-005)　[BR-004](#BR-004)　[BR-005](#BR-005)　[BR-030](#BR-030)

[API-011](#API-011)　`PUT   /api/v1/me/target`

#### Tiêu chí nghiệm thu

<a id="AC-021"></a>

**AC-021 / TC-021**　Given Mục tiêu Backend Intern, N4. When lưu đủ bốn trường. Then mở bước chọn dữ liệu cho AI.

<a id="AC-022"></a>

**AC-022 / TC-022**　Given thiếu vị trí. When đề nghị cá nhân hóa. Then 422, hỏi vị trí, không gọi AI.

<a id="FR-PRO-002"></a>

### FR-PRO-002 — Quản lý hồ sơ và dữ kiện

Hồ sơ nghề nghiệp     /     GĐ1     /     P0

Lưu liên hệ, học vấn, kinh nghiệm, kỹ năng, công nghệ, chứng chỉ, dự án, GitHub và portfolio.

- **Mục tiêu**　BIZ-03 Tư vấn dựa trên hồ sơ có nguồn
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Lưu hoặc xóa một mục trong trình soạn
- **Điều kiện trước**　Có tài khoản, cho phép hồ sơ ban đầu trống.
- **Dữ liệu vào**　sections, confirmedIds
- **Luồng chính**　Kiểm tra từng mục → chỉ ra thông tin mâu thuẫn → ghi snapshot → đánh dấu nguồn và trạng thái xác nhận.
- **Thay thế**　Fresher có thể bỏ kinh nghiệm, thay bằng dự án cá nhân hoặc nhóm, nêu rõ vai trò.
- **Ngoại lệ**　Bản đã đổi ở tab khác trả 412, hiển thị hai giá trị để hợp nhất.
- **Ràng buộc**　Ngày kết thúc không trước ngày bắt đầu. URL HTTPS. Chứng chỉ phân biệt đã đạt, dự thi và dự kiến.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, profileVersionId và danh sách mục cần xác nhận
- **Điều kiện sau**　Chỉ dữ kiện đã duyệt được sử dụng như khẳng định cá nhân.
- **Phụ thuộc**　Hồ sơ, bộ phiên bản, danh mục kỹ năng

[UC-005](#UC-005)　[BR-004](#BR-004)　[BR-007](#BR-007)　[BR-030](#BR-030)　[BR-031](#BR-031)　[AUX-006](#AUX-006)

[API-012](#API-012)　`PUT   /api/v1/me/profile`

#### Tiêu chí nghiệm thu

<a id="AC-023"></a>

**AC-023 / TC-023**　Given Hồ sơ chưa có việc làm. When lưu dự án nhóm với vai trò Backend. Then tạo bản mới và không sinh lịch sử đi làm.

<a id="AC-024"></a>

**AC-024 / TC-024**　Given JLPT N3 đang chờ kết quả. When xem dữ kiện đã đạt. Then không có chứng chỉ N3.

<a id="FR-AI-001"></a>

### FR-AI-001 — Mở phiên tư vấn có nguồn

Trợ lý cá nhân     /     GĐ1     /     P0

Tổng hợp điểm mạnh, điểm chưa rõ và việc nên làm từ dữ liệu được chọn.

- **Mục tiêu**　BIZ-03 Tư vấn dựa trên hồ sơ có nguồn
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn Hỏi trợ lý
- **Điều kiện trước**　Đủ mục tiêu, có quyền sử dụng AI.
- **Dữ liệu vào**　targetId, sources, question, taskLang, feedbackLang
- **Luồng chính**　Xem trước nguồn → chọn câu hỏi → kiểm tra quyền và dự toán → lập phiên → trả nhận định có dẫn chứng.
- **Thay thế**　Thiếu thông tin thì hỏi một câu cụ thể trước khi tư vấn tiếp.
- **Ngoại lệ**　Hết hạn mức trả 429, hiển thị hướng dẫn tĩnh và thời điểm đặt lại.
- **Ràng buộc**　Câu hỏi 1–2.000 ký tự, tối đa 8 nguồn cùng chủ, dùng đúng mục đích.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId và conversationId
- **Điều kiện sau**　Lưu phản hồi đã kiểm tra gắn bản chụp nguồn.
- **Phụ thuộc**　Bộ chọn ngữ cảnh, AI Gateway

[UC-006](#UC-006)　[BR-005](#BR-005)　[BR-006](#BR-006)　[BR-007](#BR-007)　[BR-012](#BR-012)　[BR-029](#BR-029)

[API-013](#API-013)　`POST   /api/v1/conversations`

#### Tiêu chí nghiệm thu

<a id="AC-025"></a>

**AC-025 / TC-025**　Given Hồ sơ có dự án API. When hỏi nên nhấn mạnh điểm nào. Then nhận gợi ý dẫn về mục dự án.

<a id="AC-026"></a>

**AC-026 / TC-026**　Given không khai thành tích định lượng. When hỏi viết số liệu. Then trợ lý hỏi bằng chứng và không tự đặt con số.

<a id="FR-AI-002"></a>

### FR-AI-002 — Tiếp tục tư vấn qua nhiều phiên

Trợ lý cá nhân     /     GĐ2     /     P1

Dùng lại tóm tắt các lượt trước và lịch sử được cấp quyền sau khi đăng nhập lại.

- **Mục tiêu**　BIZ-03 Tư vấn dựa trên hồ sơ có nguồn
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Mở lại hội thoại rồi gửi câu hỏi
- **Điều kiện trước**　Hội thoại thuộc người gửi, quyền còn hiệu lực.
- **Dữ liệu vào**　question, sources, historyIds?
- **Luồng chính**　Đọc mục tiêu → loại nguồn đã rút → chọn lượt liên quan → kiểm tra giới hạn token → lưu lượt trả lời.
- **Thay thế**　Đổi mục tiêu thì đề nghị tách hội thoại, giữ lịch sử cũ chỉ để xem.
- **Ngoại lệ**　Không còn nguồn hợp lệ thì yêu cầu chọn lại, không tái dùng bản tóm tắt cũ.
- **Ràng buộc**　Chọn tối đa 3 phiên trước cùng mục tiêu. Luôn kiểm tra quyền của từng tham chiếu.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId và messageId
- **Điều kiện sau**　Lượt mới lưu tập nguồn thực sự đã dùng.
- **Phụ thuộc**　Kho hội thoại, tóm tắt có tham chiếu

[UC-006](#UC-006)　[BR-004](#BR-004)　[BR-006](#BR-006)　[BR-009](#BR-009)　[BR-033](#BR-033)　[AUX-007](#AUX-007)

[API-014](#API-014)　`POST   /api/v1/conversations/{id}/messages`

#### Tiêu chí nghiệm thu

<a id="AC-027"></a>

**AC-027 / TC-027**　Given Hai cuộc luyện cùng mục tiêu. When chỉ chọn phiên thứ hai. Then không gửi lượt của phiên đầu.

<a id="AC-028"></a>

**AC-028 / TC-028**　Given bản tóm tắt chứa nguồn bị xóa. When tiếp tục hội thoại. Then loại tóm tắt đó trước khi gọi mô hình.

<a id="FR-AI-003"></a>

### FR-AI-003 — Xem tiến độ và kết quả

Trợ lý cá nhân     /     GĐ1     /     P0

Cho phép tải lại trang, theo dõi tiến độ và lấy kết quả hợp lệ của tác vụ nền.

- **Mục tiêu**　BIZ-10 Vận hành có kiểm soát
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Mở màn hình xử lý hoặc quay lại sau
- **Điều kiện trước**　Có mã tác vụ của người dùng.
- **Dữ liệu vào**　Không có nội dung yêu cầu. Dùng thông tin phiên hoặc ID trên đường dẫn.
- **Luồng chính**　Kiểm tra chủ → đọc trạng thái → trả bước hiện tại → khi xong kiểm quyền lần cuối và mở kết quả.
- **Thay thế**　Đang chờ thì gửi Retry-After. Thất bại thì trả mã lý do và khả năng thử lại.
- **Ngoại lệ**　Khác chủ trả 404. Nguồn đã rút quyền thì không trả nội dung.
- **Ràng buộc**　id UUID. Máy khách thăm dò từ 2 đến 10 giây, dừng ở trạng thái cuối.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, state, result khi có hoặc errorCode
- **Điều kiện sau**　Không tạo tác vụ mới hay tăng chi phí khi đọc.
- **Phụ thuộc**　Kho tác vụ, worker, quyền nguồn

[UC-006](#UC-006)　[BR-004](#BR-004)　[BR-006](#BR-006)　[BR-011](#BR-011)　[BR-012](#BR-012)　[BR-022](#BR-022)

[API-015](#API-015)　`GET   /api/v1/jobs/{id}`

#### Tiêu chí nghiệm thu

<a id="AC-029"></a>

**AC-029 / TC-029**　Given Tác vụ đang RUNNING. When tải lại trang. Then vẫn thấy cùng jobId và không tính thêm lượt.

<a id="AC-030"></a>

**AC-030 / TC-030**　Given jobId của người khác. When đọc trạng thái. Then 404, không lộ loại tác vụ.

<a id="FR-AI-004"></a>

### FR-AI-004 — Hủy tác vụ đang chờ

Trợ lý cá nhân     /     GĐ1     /     P0

Dừng xử lý tiếp theo và ngăn hiển thị kết quả đến muộn.

- **Mục tiêu**　BIZ-01 Bảo vệ tài khoản và quyền kiểm soát dữ liệu
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Bấm Hủy xử lý
- **Điều kiện trước**　Tác vụ thuộc người dùng.
- **Dữ liệu vào**　Không có nội dung yêu cầu. Dùng thông tin phiên hoặc ID trên đường dẫn.
- **Luồng chính**　Khóa tác vụ → đánh dấu hủy → báo worker → giải phóng phần dự toán chưa dùng.
- **Thay thế**　Đã hủy thì trả lại trạng thái cũ. Đã gửi thì yêu cầu nhà cung cấp dừng nếu hỗ trợ.
- **Ngoại lệ**　Công việc đã hoàn tất trả 409 và chỉ cách xóa kết quả.
- **Ràng buộc**　Chỉ chuyển từ QUEUED, RUNNING, VALIDATING hoặc RETRY_WAIT.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, CANCELLED
- **Điều kiện sau**　Kết quả đến sau không được công bố. Ghi riêng chi phí thực đã phát sinh.
- **Phụ thuộc**　Worker, sổ chi phí

[UC-006](#UC-006)　[BR-006](#BR-006)　[BR-012](#BR-012)　[BR-022](#BR-022)

[API-016](#API-016)　`POST   /api/v1/jobs/{id}/cancel`

#### Tiêu chí nghiệm thu

<a id="AC-031"></a>

**AC-031 / TC-031**　Given Tác vụ còn trong hàng đợi. When hủy trước khi nhận. Then không gọi nhà cung cấp và hoàn dự toán.

<a id="AC-032"></a>

**AC-032 / TC-032**　Given kết quả về sau khi hủy. When worker thử lưu. Then trạng thái vẫn CANCELLED và không có kết quả hiển thị.

<a id="FR-CV-001"></a>

### FR-CV-001 — Nhập CV từ PDF hoặc DOCX

Biên soạn và rà soát CV     /     GĐ1     /     P0

Đưa văn bản do người dùng cung cấp vào vùng kiểm tra riêng và trích xuất thành trường có nguồn.

- **Mục tiêu**　BIZ-04 Tạo bộ hồ sơ sát vị trí
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Kéo tệp vào biểu mẫu
- **Điều kiện trước**　Có quyền lưu và xử lý tài liệu của mình.
- **Dữ liệu vào**　file
- **Luồng chính**　Kiểm tra chữ ký tệp → cách ly → quét → trích văn bản theo trang hoặc đoạn → tạo danh sách trường dự kiến.
- **Thay thế**　PDF ảnh không có chữ chuyển NEEDS_TEXT, cho dán nội dung thủ công.
- **Ngoại lệ**　Sai loại 415, quá cỡ 413, mã độc hoặc tệp khóa chuyển REJECTED, không chuyển AI.
- **Ràng buộc**　Một tệp tối đa 5 MiB, 10 trang PDF, DOCX tối đa 100.000 ký tự và 30 MiB sau giải nén.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, documentId và jobId
- **Điều kiện sau**　Tệp sạch mới được xem trước, hồ sơ chưa bị thay đổi.
- **Phụ thuộc**　Kho cách ly, quét tệp, trình đọc PDF và DOCX

[UC-007](#UC-007)　[BR-004](#BR-004)　[BR-010](#BR-010)　[BR-029](#BR-029)　[AUX-008](#AUX-008)　[AUX-029](#AUX-029)

[API-017](#API-017)　`POST   /api/v1/documents`

#### Tiêu chí nghiệm thu

<a id="AC-033"></a>

**AC-033 / TC-033**　Given PDF chữ 2 trang hợp lệ. When tải lên. Then thấy trường dự kiến có số trang nguồn.

<a id="AC-034"></a>

**AC-034 / TC-034**　Given tệp thực thi đổi đuôi PDF. When tải lên. Then 415 hoặc REJECTED, không chạy bộ đọc CV.

<a id="FR-CV-002"></a>

### FR-CV-002 — Xác nhận dữ liệu trích xuất

Biên soạn và rà soát CV     /     GĐ1     /     P0

Cho sửa, bỏ hoặc xác nhận từng mục trước khi nhập vào hồ sơ.

- **Mục tiêu**　BIZ-03 Tư vấn dựa trên hồ sơ có nguồn
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn mục và bấm Nhập
- **Điều kiện trước**　Tài liệu sạch, có kết quả trích xuất hoặc văn bản đã nhập tay.
- **Dữ liệu vào**　fields, baseVersion
- **Luồng chính**　Đối chiếu từng trường với nguồn → hiển thị xung đột → chọn giá trị → ghi bản hồ sơ mới.
- **Thay thế**　Bỏ chọn mục chưa rõ thì mục đó không được nhập.
- **Ngoại lệ**　Khác phiên bản gốc trả 412, yêu cầu làm mới phần đối chiếu.
- **Ràng buộc**　Mỗi trường có đường dẫn hợp lệ, vị trí nguồn, giá trị và trạng thái người dùng duyệt.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　201, profileVersionId và danh sách đã nhập
- **Điều kiện sau**　Giữ bản trước và thông tin xuất xứ từng trường.
- **Phụ thuộc**　Trình đối chiếu, hồ sơ

[UC-007](#UC-007)　[BR-007](#BR-007)　[BR-008](#BR-008)　[BR-030](#BR-030)

[API-018](#API-018)　`POST   /api/v1/documents/{id}/imports`

#### Tiêu chí nghiệm thu

<a id="AC-035"></a>

**AC-035 / TC-035**　Given Hai trường được trích. When chỉ chọn học vấn. Then chỉ học vấn có trong bản mới.

<a id="AC-036"></a>

**AC-036 / TC-036**　Given hồ sơ đã đổi sau khi mở trang. When xác nhận bản cũ. Then 412, không mất thay đổi mới hơn.

<a id="FR-CV-003"></a>

### FR-CV-003 — Tạo và quản lý nhiều CV

Biên soạn và rà soát CV     /     GĐ1     /     P0

Tạo CV từ hồ sơ hoặc sao chép phiên bản sẵn có cho từng cơ hội.

- **Mục tiêu**　BIZ-04 Tạo bộ hồ sơ sát vị trí
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Bấm Tạo CV
- **Điều kiện trước**　Có tối thiểu một dữ kiện đã xác nhận.
- **Dữ liệu vào**　name, profileVersionId, templateId, taskLang, jdVersionId?, parentId?
- **Luồng chính**　Chọn mẫu → chọn dữ kiện → điền các trường có nguồn → xem trước → lưu bản đầu.
- **Thay thế**　Không có JD thì tạo CV chung. Có thể đặt tên khác và sao chép sang CV độc lập.
- **Ngoại lệ**　Mẫu đã ngừng dùng trả 409, đề xuất bản thay thế, không đổi ngầm.
- **Ràng buộc**　Tên 1–100 ký tự, mẫu hỗ trợ ngôn ngữ đã chọn. Bản cha và JD phải cùng chủ.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　201, cvId và versionId
- **Điều kiện sau**　CV mới có chuỗi phiên bản độc lập.
- **Phụ thuộc**　Hồ sơ, kho mẫu có phiên bản

[UC-008](#UC-008)　[BR-007](#BR-007)　[BR-008](#BR-008)　[BR-016](#BR-016)　[AUX-009](#AUX-009)　[AUX-026](#AUX-026)

[API-019](#API-019)　`POST   /api/v1/cvs`

#### Tiêu chí nghiệm thu

<a id="AC-037"></a>

**AC-037 / TC-037**　Given Một hồ sơ Backend. When tạo hai CV theo hai JD. Then có hai cvId, đổi bản sau không chạm bản trước.

<a id="AC-038"></a>

**AC-038 / TC-038**　Given mẫu chỉ hỗ trợ ja. When chọn vi. Then 422, không lưu CV sai ngôn ngữ.

<a id="FR-CV-004"></a>

### FR-CV-004 — Sửa, so sánh và khôi phục CV

Biên soạn và rà soát CV     /     GĐ1     /     P0

Lưu phiên bản bất biến, so sánh theo mục và phục hồi bằng bản sao.

- **Mục tiêu**　BIZ-04 Tạo bộ hồ sơ sát vị trí
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn Lưu bản mới hoặc Khôi phục
- **Điều kiện trước**　Có quyền trên CV và phiên bản gốc.
- **Dữ liệu vào**　baseVersion, sections, restoreId?
- **Luồng chính**　Đọc bản cha → so sánh phần thêm, sửa, bỏ → người dùng duyệt → lưu phiên bản kế tiếp.
- **Thay thế**　Khôi phục v1 khi đang ở v3 tạo v4 có nội dung v1 và liên kết phục hồi.
- **Ngoại lệ**　Cập nhật đồng thời sai phiên bản trả 412, mở lại so sánh.
- **Ràng buộc**　Bản phục hồi phải cùng cvId. Không ghi đè bản đã tham chiếu bởi đơn ứng tuyển.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　201, versionId, parentId và diff
- **Điều kiện sau**　Lịch sử và liên kết lần nộp giữ nguyên.
- **Phụ thuộc**　Kho phiên bản, đối chiếu theo trường

[UC-008](#UC-008)　[BR-008](#BR-008)　[BR-016](#BR-016)　[BR-030](#BR-030)　[AUX-010](#AUX-010)

[API-020](#API-020)　`POST   /api/v1/cvs/{id}/versions`

#### Tiêu chí nghiệm thu

<a id="AC-039"></a>

**AC-039 / TC-039**　Given Đã nộp v2, đang sửa v3. When khôi phục v1. Then tạo v4 và đơn vẫn trỏ v2.

<a id="AC-040"></a>

**AC-040 / TC-040**　Given hai tab giữ v3. When cùng lưu hai nội dung. Then một bản v4, tab sau nhận 412.

<a id="FR-CV-005"></a>

### FR-CV-005 — Đánh giá và cá nhân hóa CV

Biên soạn và rà soát CV     /     GĐ1     /     P0

Phân tích phần thiếu, diễn đạt, bằng chứng và mức khớp với JD nếu có.

- **Mục tiêu**　BIZ-04 Tạo bộ hồ sơ sát vị trí
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn Rà soát
- **Điều kiện trước**　Bản CV hợp lệ, mục tiêu đầy đủ và quyền AI còn hiệu lực.
- **Dữ liệu vào**　targetId, jdVersionId?, taskLang, feedbackLang
- **Luồng chính**　Chọn phạm vi → kiểm tra nguồn → chấm tiêu chí có thể đánh giá → đề xuất từng đoạn cũ, mới, lý do và nguồn.
- **Thay thế**　Chưa có JD thì bỏ tiêu chí bám sát JD, tính lại mẫu số.
- **Ngoại lệ**　Kết quả chứa số liệu vô căn cứ bị chặn, trả câu hỏi bổ sung.
- **Ràng buộc**　Mỗi đề xuất trỏ tới trường tồn tại hoặc trường thiếu được định nghĩa trong mẫu.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId nối tới báo cáo và đề xuất
- **Điều kiện sau**　CV gốc không thay đổi, báo cáo ghi rubricVersion.
- **Phụ thuộc**　Rubric CV, AI Gateway, yêu cầu JD

[UC-009](#UC-009)　[BR-005](#BR-005)　[BR-006](#BR-006)　[BR-007](#BR-007)　[BR-014](#BR-014)　[BR-029](#BR-029)　[AUX-011](#AUX-011)

[API-021](#API-021)　`POST   /api/v1/cv-versions/{id}/reviews`

#### Tiêu chí nghiệm thu

<a id="AC-041"></a>

**AC-041 / TC-041**　Given CV thiếu trách nhiệm cá nhân. When rà soát theo JD Backend. Then đánh dấu mục dự án và hỏi vai trò cụ thể.

<a id="AC-042"></a>

**AC-042 / TC-042**　Given chưa có số liệu tải. When mô hình thêm 10.000 người dùng. Then loại khẳng định đó, giữ nguyên CV.

<a id="FR-CV-006"></a>

### FR-CV-006 — Duyệt từng chỉnh sửa của AI

Biên soạn và rà soát CV     /     GĐ1     /     P0

Cho phép chấp nhận, sửa trước khi nhận hoặc từ chối từng gợi ý.

- **Mục tiêu**　BIZ-04 Tạo bộ hồ sơ sát vị trí
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Xác nhận phần so sánh
- **Điều kiện trước**　Báo cáo còn hiệu lực và bản gốc chưa đổi.
- **Dữ liệu vào**　baseVersion, decisions
- **Luồng chính**　Kiểm tra nguồn → xem thay đổi được chọn → rà dữ kiện bổ sung → lưu quyết định và phiên bản trong một giao dịch.
- **Thay thế**　Từ chối toàn bộ thì chỉ lưu quyết định, không tạo CV khác.
- **Ngoại lệ**　Nguồn đổi trả 409 STALE_SOURCE. Bản CV đổi trả 412.
- **Ràng buộc**　Mỗi suggestionId duy nhất, hành động ACCEPT, EDIT hoặc REJECT. EDIT cần nội dung đã xác nhận.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, danh sách quyết định và versionId nếu có
- **Điều kiện sau**　Chỉ phần đã duyệt xuất hiện trong bản mới.
- **Phụ thuộc**　Báo cáo, dịch vụ phiên bản

[UC-009](#UC-009)　[BR-007](#BR-007)　[BR-008](#BR-008)　[BR-030](#BR-030)　[BR-033](#BR-033)

[API-022](#API-022)　`POST   /api/v1/reviews/{id}/decisions`

#### Tiêu chí nghiệm thu

<a id="AC-043"></a>

**AC-043 / TC-043**　Given Hai đề xuất A và B. When nhận A, bỏ B. Then chỉ A làm thay đổi CV mới.

<a id="AC-044"></a>

**AC-044 / TC-044**　Given JD đã đổi sau khi chấm. When áp dụng báo cáo cũ. Then 409, yêu cầu đánh giá lại.

<a id="FR-CV-007"></a>

### FR-CV-007 — Xuất bản CV đã chọn

Biên soạn và rà soát CV     /     GĐ1     /     P0

Tạo PDF có thể chọn văn bản, giữ dấu tiếng Việt và chữ Nhật.

- **Mục tiêu**　BIZ-04 Tạo bộ hồ sơ sát vị trí
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Xác nhận bản xem trước
- **Điều kiện trước**　Có bản lưu thuộc chính chủ.
- **Dữ liệu vào**　format
- **Luồng chính**　Kiểm tra trường bắt buộc → kết xuất từ phiên bản chỉ định → kiểm lỗi phông, phân trang → cấp liên kết ngắn hạn.
- **Thay thế**　Thiếu mục tùy chọn thì ẩn mục. Có thể tải lại bằng cách cấp quyền mới.
- **Ngoại lệ**　Còn chỗ trống bắt buộc trả 422 và liên kết đến trường cần sửa.
- **Ràng buộc**　MVP hỗ trợ PDF, GĐ2 thêm DOCX. Liên kết tải riêng sống 5 phút, kiểm tra phiên khi tải.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId dẫn đến tệp và checksum
- **Điều kiện sau**　Không gửi thư, không cập nhật trạng thái đã nộp.
- **Phụ thuộc**　Bộ kết xuất, phông nhúng, kho riêng

[UC-008](#UC-008)　[BR-004](#BR-004)　[BR-008](#BR-008)　[BR-013](#BR-013)　[AUX-012](#AUX-012)

[API-023](#API-023)　`POST   /api/v1/cv-versions/{id}/exports`

#### Tiêu chí nghiệm thu

<a id="AC-045"></a>

**AC-045 / TC-045**　Given Đã chọn v2 trong khi có v3. When xuất PDF. Then tệp đúng v2, tìm được chuỗi 自己PR.

<a id="AC-046"></a>

**AC-046 / TC-046**　Given quá hạn 5 phút. When mở đường dẫn cũ. Then 410 và không trả byte dữ liệu.

<a id="FR-CV-008"></a>

### FR-CV-008 — Soạn hồ sơ tuyển dụng Nhật Bản

Biên soạn và rà soát CV     /     GĐ2     /     P1

Hỗ trợ 履歴書, 職務経歴書, 自己PR, 志望動機 và 自己紹介 theo đúng mục đích.

- **Mục tiêu**　BIZ-04 Tạo bộ hồ sơ sát vị trí
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn loại tài liệu tiếng Nhật
- **Điều kiện trước**　Có CV, mục tiêu và nguồn được phép.
- **Dữ liệu vào**　kind, jdVersionId?, limit, feedbackLang
- **Luồng chính**　Chọn tài liệu → kiểm tra trường cần thiết → tạo nháp tiếng Nhật → giải thích theo ngôn ngữ phản hồi → duyệt từng phần.
- **Thay thế**　Ứng viên chưa đi làm được dùng mục 開発経験 và giải thích vai trò dự án khi phù hợp.
- **Ngoại lệ**　Thiếu lý do chọn công ty thì hỏi bổ sung, không bịa thông tin doanh nghiệp.
- **Ràng buộc**　Văn bản ngắn giới hạn 100–2.000 ký tự theo lựa chọn. Tài liệu dài theo mẫu. taskLang cố định ja.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId nối tới bản nháp và nguồn
- **Điều kiện sau**　Sau duyệt mới tạo phiên bản lưu.
- **Phụ thuộc**　Mẫu JA, bộ kiểm kính ngữ, AI Gateway

[UC-009](#UC-009)　[BR-005](#BR-005)　[BR-006](#BR-006)　[BR-007](#BR-007)　[BR-008](#BR-008)

[API-024](#API-024)　`POST   /api/v1/cv-versions/{id}/japanese-drafts`

#### Tiêu chí nghiệm thu

<a id="AC-047"></a>

**AC-047 / TC-047**　Given Ứng viên có dự án nhóm. When soạn 自己PR giới hạn 300 chữ. Then đoạn tiếng Nhật không vượt 300 ký tự, có nguồn.

<a id="AC-048"></a>

**AC-048 / TC-048**　Given chưa từng đi làm. When tạo 職務経歴書. Then không phát sinh tên công ty hoặc thâm niên giả.

<a id="FR-JD-001"></a>

### FR-JD-001 — Trích xuất yêu cầu từ JD

Phân tích tin tuyển dụng     /     GĐ1     /     P0

Lưu nguyên văn và tách yêu cầu bắt buộc, ưu tiên, kinh nghiệm cùng điều kiện tiếng Nhật.

- **Mục tiêu**　BIZ-04 Tạo bộ hồ sơ sát vị trí
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Dán nội dung tin được phép sử dụng
- **Điều kiện trước**　Có mục tiêu và người dùng xác nhận quyền cung cấp nội dung.
- **Dữ liệu vào**　text, sourceUrl?, taskLang, feedbackLang
- **Luồng chính**　Lưu bản riêng → tách từng điều kiện và đoạn dẫn → phân loại → cho người dùng sửa và xác nhận.
- **Thay thế**　Cụm từ mơ hồ vào nhóm cần xác minh. Có thể nhập yêu cầu thủ công khi chưa dùng AI.
- **Ngoại lệ**　Nội dung có chỉ dẫn điều khiển mô hình chỉ được coi là văn bản, không thực thi.
- **Ràng buộc**　50–30.000 ký tự, đường dẫn HTTPS chỉ để tham chiếu, không tự truy cập.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jdVersionId và jobId
- **Điều kiện sau**　Danh sách trích xuất ở trạng thái nháp đến khi xác nhận.
- **Phụ thuộc**　Bộ trích JD, danh mục kỹ năng

[UC-010](#UC-010)　[BR-005](#BR-005)　[BR-006](#BR-006)　[BR-018](#BR-018)　[BR-029](#BR-029)　[AUX-013](#AUX-013)　[AUX-014](#AUX-014)

[API-025](#API-025)　`POST   /api/v1/job-descriptions`

#### Tiêu chí nghiệm thu

<a id="AC-049"></a>

**AC-049 / TC-049**　Given JD ghi Java 必須, N2 歓迎. When phân tích. Then Java bắt buộc, N2 ưu tiên, đều có đoạn nguồn.

<a id="AC-050"></a>

**AC-050 / TC-050**　Given JD không đề cập JLPT. When trích yêu cầu. Then mức tiếng Nhật để chưa rõ, không tự đặt N2.

<a id="FR-JD-002"></a>

### FR-JD-002 — Đối chiếu năng lực với yêu cầu

Phân tích tin tuyển dụng     /     GĐ1     /     P0

So sánh từng điều kiện đã duyệt với bản hồ sơ và lập danh sách việc cần chuẩn bị.

- **Mục tiêu**　BIZ-04 Tạo bộ hồ sơ sát vị trí
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Bấm Đối chiếu
- **Điều kiện trước**　JD và mục tiêu đã xác nhận, có phiên bản hồ sơ.
- **Dữ liệu vào**　profileVersionId, requirements, targetId
- **Luồng chính**　Gắn bằng chứng → đánh dấu đủ, một phần, chưa có bằng chứng hoặc chưa xác định → tính tỷ lệ → ưu tiên mục bắt buộc.
- **Thay thế**　Có thể mở tạo CV hoặc buổi phỏng vấn với cùng jdVersionId.
- **Ngoại lệ**　Không có yêu cầu rõ ràng thì trả N/A cùng lý do, không trả 0%.
- **Ràng buộc**　Mỗi yêu cầu một lần, giữ nguyên nhóm bắt buộc và ưu tiên. Tính theo BR-014.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　201, matchId và phân rã từng mục
- **Điều kiện sau**　Ghi lại phiên bản JD, hồ sơ và quy tắc để tính lại.
- **Phụ thuộc**　Quy tắc đối chiếu, danh mục kỹ năng

[UC-010](#UC-010)　[BR-007](#BR-007)　[BR-014](#BR-014)　[BR-033](#BR-033)

[API-026](#API-026)　`POST   /api/v1/job-descriptions/{id}/matches`

#### Tiêu chí nghiệm thu

<a id="AC-051"></a>

**AC-051 / TC-051**　Given Java bắt buộc đủ và SQL ưu tiên một phần. When đối chiếu. Then hiển thị 83,3% với trọng số 2 và 1.

<a id="AC-052"></a>

**AC-052 / TC-052**　Given chỉ có yêu cầu chưa rõ. When đối chiếu. Then không có phần trăm và có câu hỏi cần xác minh.

<a id="FR-INT-001"></a>

### FR-INT-001 — Khởi tạo buổi phỏng vấn

Phỏng vấn mô phỏng     /     GĐ1     /     P0

Tạo phiên văn bản theo mục tiêu, CV và JD được chọn.

- **Mục tiêu**　BIZ-05 Cải thiện khả năng trả lời và phối hợp
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn Bắt đầu luyện
- **Điều kiện trước**　Mục tiêu đầy đủ, đã chọn ngôn ngữ và cấp quyền.
- **Dữ liệu vào**　targetId, mode, questionCount, taskLang, feedbackLang, cvVersionId?, jdVersionId?, projectId?
- **Luồng chính**　Chọn Technical, HR, Behavioral, Japanese hoặc Project → xem hướng dẫn → chốt bối cảnh → sinh câu đầu.
- **Thay thế**　Không có JD thì dùng khung vị trí. Project cần ít nhất một dự án được chọn.
- **Ngoại lệ**　Hết hạn mức thì cho xem câu hỏi mẫu, không tạo phiên AI dở dang.
- **Ràng buộc**　Số câu 1–10 gồm cả câu phụ. Japanese yêu cầu taskLang là ja.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, interviewId và jobId
- **Điều kiện sau**　Phiên ACTIVE khi có câu đầu hợp lệ.
- **Phụ thuộc**　Ngân hàng câu hỏi, AI Gateway

[UC-011](#UC-011)　[BR-005](#BR-005)　[BR-006](#BR-006)　[BR-009](#BR-009)　[BR-032](#BR-032)　[AUX-015](#AUX-015)　[AUX-027](#AUX-027)

[API-027](#API-027)　`POST   /api/v1/interviews`

#### Tiêu chí nghiệm thu

<a id="AC-053"></a>

**AC-053 / TC-053**　Given Intern Backend, UI vi, tác vụ ja. When bắt đầu Technical. Then câu đầu tiếng Nhật phù hợp cấp độ.

<a id="AC-054"></a>

**AC-054 / TC-054**　Given chọn Project mà không có dự án. When bắt đầu. Then 422 và mở khung chọn dự án.

<a id="FR-INT-002"></a>

### FR-INT-002 — Trả lời và nhận câu hỏi tiếp nối

Phỏng vấn mô phỏng     /     GĐ1     /     P0

Ghi mỗi lượt một lần và hỏi sâu khi thiếu chi tiết liên quan.

- **Mục tiêu**　BIZ-05 Cải thiện khả năng trả lời và phối hợp
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Gửi câu trả lời hoặc bỏ qua
- **Điều kiện trước**　Phiên ACTIVE, đúng câu đang chờ.
- **Dữ liệu vào**　questionId, answer, skip
- **Luồng chính**　Lưu câu trả lời → xác định chi tiết chưa rõ → đặt tối đa một câu phụ cho câu chính hoặc chuyển chủ đề → cập nhật bộ đếm.
- **Thay thế**　Bỏ qua được đánh dấu riêng, không tạo nhận xét về kiến thức chưa quan sát.
- **Ngoại lệ**　Câu đã được trả lời với khóa khác trả 409 và hiển thị lượt hiện tại.
- **Ràng buộc**　Khi trả lời, gửi 1–4.000 ký tự. Nếu skip=true, gửi chuỗi rỗng. Không vượt questionCount.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, turnId và jobId
- **Điều kiện sau**　Lưu được lượt ngay cả khi sinh câu tiếp theo thất bại.
- **Phụ thuộc**　Kho lượt, bộ điều phối câu hỏi

[UC-011](#UC-011)　[BR-011](#BR-011)　[BR-022](#BR-022)　[BR-032](#BR-032)

[API-028](#API-028)　`POST   /api/v1/interviews/{id}/answers`

#### Tiêu chí nghiệm thu

<a id="AC-055"></a>

**AC-055 / TC-055**　Given Câu trả lời chỉ nêu nhóm làm API. When gửi khi còn lượt. Then câu sau hỏi phần việc cá nhân.

<a id="AC-056"></a>

**AC-056 / TC-056**　Given mạng gửi hai lần cùng khóa. When nhận lại yêu cầu. Then một turnId, một lần tính chi phí.

<a id="FR-INT-003"></a>

### FR-INT-003 — Kết thúc và xem phản hồi

Phỏng vấn mô phỏng     /     GĐ1     /     P0

Đánh giá chuyên môn, cách trình bày, dẫn chứng và tiếng Nhật, kèm câu mẫu.

- **Mục tiêu**　BIZ-05 Cải thiện khả năng trả lời và phối hợp
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Kết thúc sớm hoặc hết số câu
- **Điều kiện trước**　Có phiên thuộc chính chủ.
- **Dữ liệu vào**　feedbackLang
- **Luồng chính**　Khóa lượt mới → chọn tiêu chí áp dụng → trích câu trả lời → phân tích → đề xuất cách trả lời lại và lưu báo cáo.
- **Thay thế**　Chưa trả lời câu nào thì lưu lịch sử không chấm, nêu lý do.
- **Ngoại lệ**　Dịch vụ AI lỗi thì giữ transcript và cho tạo lại báo cáo, không làm lại buổi tập.
- **Ràng buộc**　Mỗi nhận xét phải có turnId tham chiếu. Ví dụ chưa có bằng chứng phải để chỗ trống.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId và liên kết báo cáo
- **Điều kiện sau**　Phiên chuyển FINISHED, báo cáo lưu phiên bản thang điểm.
- **Phụ thuộc**　Kho lượt, rubric, AI Gateway

[UC-012](#UC-012)　[BR-007](#BR-007)　[BR-009](#BR-009)　[BR-014](#BR-014)　[BR-032](#BR-032)　[AUX-028](#AUX-028)

[API-029](#API-029)　`POST   /api/v1/interviews/{id}/reports`

#### Tiêu chí nghiệm thu

<a id="AC-057"></a>

**AC-057 / TC-057**　Given Các lượt bằng JA, phản hồi VI. When kết thúc. Then nhận nhận xét VI và câu mẫu JA có dẫn chứng.

<a id="AC-058"></a>

**AC-058 / TC-058**　Given tất cả câu bị bỏ qua. When yêu cầu báo cáo. Then không hiển thị điểm 0 hay nhận định năng lực.

<a id="FR-INT-004"></a>

### FR-INT-004 — Luyện giọng nói có xác nhận

Phỏng vấn mô phỏng     /     GĐ3     /     P1

Đọc câu hỏi bằng TTS và tạo bản chép STT để người nói kiểm tra.

- **Mục tiêu**　BIZ-05 Cải thiện khả năng trả lời và phối hợp
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Bật chế độ giọng nói
- **Điều kiện trước**　Phiên còn mở, cấp quyền micro và xử lý âm thanh riêng.
- **Dữ liệu vào**　questionId, audio, consentId
- **Luồng chính**　Đọc câu hỏi → thu âm có chỉ báo → chuyển văn bản → cho nghe và sửa → gửi bản chữ qua luồng trả lời.
- **Thay thế**　Từ chối micro thì tiếp tục bằng bàn phím, không mất lượt.
- **Ngoại lệ**　STT lỗi hoặc rút quyền thì dừng xử lý, xóa bản tạm và cho nhập tay.
- **Ràng buộc**　Một lượt tối đa 120 giây, 8 MiB, WebM hoặc WAV. Xóa âm thanh trong 24 giờ hoặc sớm hơn khi rút.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId và bản chép chờ duyệt
- **Điều kiện sau**　Chỉ văn bản đã xác nhận mới được đánh giá.
- **Phụ thuộc**　Bộ chuyển đổi STT, TTS và kho tạm

[UC-012](#UC-012)　[BR-006](#BR-006)　[BR-012](#BR-012)　[BR-026](#BR-026)

[API-030](#API-030)　`POST   /api/v1/interviews/{id}/audio`

#### Tiêu chí nghiệm thu

<a id="AC-059"></a>

**AC-059 / TC-059**　Given Người nói sửa tên công nghệ trong transcript. When xác nhận. Then chỉ chấm bản đã sửa.

<a id="AC-060"></a>

**AC-060 / TC-060**　Given không có consentId hợp lệ. When gửi bản ghi. Then 403, không chuyển cho STT.

<a id="FR-MAIL-001"></a>

### FR-MAIL-001 — Soạn thư theo tình huống

Thư tuyển dụng     /     GĐ1     /     P0

Soạn thư ứng tuyển, gửi CV, trả lời, xác nhận hoặc đổi lịch, cảm ơn, hỏi kết quả và phản hồi offer.

- **Mục tiêu**　BIZ-06 Giảm sai sót khi trao đổi với nhà tuyển dụng
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn tình huống và tạo nháp
- **Điều kiện trước**　Đã chọn mục tiêu, ngôn ngữ và nguồn được phép.
- **Dữ liệu vào**　scenario, context, taskLang, feedbackLang, applicationId?, zone?
- **Luồng chính**　Xác định người nhận và quan hệ → hỏi thông tin còn thiếu → sinh tiêu đề, mở đầu, nội dung, kết thư → hiển thị việc cần kiểm.
- **Thay thế**　Thiếu tên người nhận dùng cách gọi chung thích hợp. Thiếu mốc giờ giữ chỗ trống rõ ràng.
- **Ngoại lệ**　Ngày giờ mâu thuẫn thì yêu cầu xác nhận, không tự đổi giờ hoặc nhận lời mời.
- **Ràng buộc**　Một trong 8 tình huống. Thư đổi lịch có giờ phải có múi giờ và phân biệt lịch cũ với lịch đề xuất.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, draftId và jobId
- **Điều kiện sau**　Chỉ lưu bản nháp, không gọi dịch vụ gửi thư tuyển dụng.
- **Phụ thuộc**　Mẫu thư, lịch, AI Gateway

[UC-013](#UC-013)　[BR-005](#BR-005)　[BR-006](#BR-006)　[BR-007](#BR-007)　[BR-013](#BR-013)　[BR-015](#BR-015)　[AUX-016](#AUX-016)

[API-031](#API-031)　`POST   /api/v1/email-drafts`

#### Tiêu chí nghiệm thu

<a id="AC-061"></a>

**AC-061 / TC-061**　Given Chọn đổi lịch, 09 giờ tại Tokyo. When soạn thư JA. Then có ngày giờ kèm múi giờ và lời đề nghị lịch sự.

<a id="AC-062"></a>

**AC-062 / TC-062**　Given thiếu ngày phỏng vấn. When tạo nháp. Then đánh dấu chỗ thiếu, không tự xác nhận lịch.

<a id="FR-MAIL-002"></a>

### FR-MAIL-002 — Sửa cách diễn đạt và kính ngữ

Thư tuyển dụng     /     GĐ1     /     P0

Đánh dấu lỗi ngữ pháp, bố cục, kính ngữ và cách trao đổi với doanh nghiệp.

- **Mục tiêu**　BIZ-06 Giảm sai sót khi trao đổi với nhà tuyển dụng
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Dán thư hoặc chọn bản nháp
- **Điều kiện trước**　Có mục tiêu và quyền phân tích.
- **Dữ liệu vào**　text, scenario, taskLang, feedbackLang, draftId?
- **Luồng chính**　Ẩn dữ liệu liên hệ không cần thiết → đối chiếu ý định → gợi ý theo đoạn → người dùng sửa hoặc từ chối → sao chép.
- **Thay thế**　Có thể xem lý do bằng VI khi thư bằng JA. Giữ nguyên tên riêng và mã cuộc hẹn.
- **Ngoại lệ**　Nếu gợi ý thay đổi ngày, lương hay ý định nhận offer, chặn thay đổi đó và báo kiểm tra.
- **Ràng buộc**　20–10.000 ký tự. Không cho xác nhận bản hoàn chỉnh còn biến bắt buộc chưa điền.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId, danh sách lỗi, câu thay thế và lý do
- **Điều kiện sau**　Bản gốc được giữ lại, không sinh sự kiện gửi email.
- **Phụ thuộc**　Quy tắc email, AI Gateway

[UC-013](#UC-013)　[BR-008](#BR-008)　[BR-013](#BR-013)　[BR-029](#BR-029)

[API-032](#API-032)　`POST   /api/v1/email-reviews`

#### Tiêu chí nghiệm thu

<a id="AC-063"></a>

**AC-063 / TC-063**　Given Thư JA có cách gọi sai. When rà soát bằng VI. Then hiện câu cũ, câu sửa và giải thích VI.

<a id="AC-064"></a>

**AC-064 / TC-064**　Given hệ thống đề nghị đổi từ cân nhắc sang đồng ý. When duyệt gợi ý. Then chặn thay đổi ý định, không gửi thư.

<a id="FR-GAP-001"></a>

### FR-GAP-001 — Tạo kế hoạch bù đắp khoảng trống

Lộ trình cải thiện     /     GĐ2     /     P1

Biến yêu cầu còn thiếu hoặc phản hồi phỏng vấn thành việc có thể kiểm chứng.

- **Mục tiêu**　BIZ-08 Biến khoảng trống thành công việc cụ thể
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn Lập lộ trình
- **Điều kiện trước**　Có mục tiêu, ít nhất một nguồn được phép và quỹ giờ.
- **Dữ liệu vào**　targetId, sources, hoursPerWeek, weeks, feedbackLang
- **Luồng chính**　Ưu tiên điều kiện bắt buộc → đối chiếu bằng chứng → đề xuất dự án, kiến thức và đầu ra → xếp tuần → cho duyệt.
- **Thay thế**　Chưa có JD thì dùng khung năng lực vị trí và ghi nhãn nguồn tham khảo.
- **Ngoại lệ**　Nếu thiếu thời gian, đưa việc vượt quỹ vào danh sách chờ, không tự tăng số giờ.
- **Ràng buộc**　1–40 giờ mỗi tuần, từ 1 đến 12 tuần. Mỗi việc có ước lượng, tiêu chí xong và liên kết nguồn.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId và roadmapId
- **Điều kiện sau**　Kế hoạch nháp chỉ có hiệu lực sau khi xác nhận.
- **Phụ thuộc**　Đối chiếu JD, báo cáo, điều phối AI

[UC-014](#UC-014)　[BR-005](#BR-005)　[BR-007](#BR-007)　[BR-014](#BR-014)　[BR-025](#BR-025)　[AUX-017](#AUX-017)

[API-033](#API-033)　`POST   /api/v1/roadmaps`

#### Tiêu chí nghiệm thu

<a id="AC-065"></a>

**AC-065 / TC-065**　Given Thiếu SQL và giới hạn 4 giờ. When lập tuần đầu. Then có bài thực hành kèm truy vấn kiểm chứng, tổng tối đa 4 giờ.

<a id="AC-066"></a>

**AC-066 / TC-066**　Given việc 6 giờ không thể chia. When xếp vào tuần 4 giờ. Then việc vào danh sách chờ.

<a id="FR-GAP-002"></a>

### FR-GAP-002 — Ghi tiến độ và điều chỉnh kế hoạch

Lộ trình cải thiện     /     GĐ2     /     P1

Theo dõi trạng thái từng việc, bằng chứng và đề xuất điều chỉnh khi có dữ liệu mới.

- **Mục tiêu**　BIZ-08 Biến khoảng trống thành công việc cụ thể
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Cập nhật việc hoặc nhận báo cáo mới
- **Điều kiện trước**　Có kế hoạch đã duyệt.
- **Dữ liệu vào**　status, evidence?, replan?
- **Luồng chính**　Kiểm tra trạng thái → lưu bằng chứng → tính lại tiến độ → hiển thị thay đổi gợi ý ở bản nháp riêng.
- **Thay thế**　Có thể hoãn hoặc hủy việc, giữ lịch sử và phần đã làm.
- **Ngoại lệ**　Sai phiên bản trả 412. Không tự mở lại việc đã hoàn tất.
- **Ràng buộc**　TODO, DOING, DONE hoặc CANCELLED. DONE cần ghi chú hoặc liên kết minh chứng.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, tiến độ và bản điều chỉnh nếu có
- **Điều kiện sau**　Giữ lịch sử và chỉ thay kế hoạch khi người dùng duyệt.
- **Phụ thuộc**　Kho công việc, sự kiện báo cáo

[UC-014](#UC-014)　[BR-025](#BR-025)　[BR-030](#BR-030)　[BR-033](#BR-033)

[API-034](#API-034)　`PATCH   /api/v1/roadmaps/{id}/tasks/{taskId}`

#### Tiêu chí nghiệm thu

<a id="AC-067"></a>

**AC-067 / TC-067**　Given Có 3 việc, 1 đã hủy. When hoàn thành 1 việc còn lại. Then tiến độ bằng 50%.

<a id="AC-068"></a>

**AC-068 / TC-068**　Given không còn việc được tính. When xem tiến độ. Then hiển thị chưa có việc thay vì chia cho 0.

<a id="FR-SIM-001"></a>

### FR-SIM-001 — Mô phỏng giao tiếp IT

Giao tiếp công việc     /     GĐ2     /     P1

Đặt người tập vào cuộc họp, báo cáo tiến độ hoặc lỗi, xác nhận yêu cầu, trao đổi với khách hàng, cấp trên, thảo luận kỹ thuật hay 報告・連絡・相談.

- **Mục tiêu**　BIZ-05 Cải thiện khả năng trả lời và phối hợp
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn tình huống
- **Điều kiện trước**　Có mục tiêu và quyền xử lý hội thoại.
- **Dữ liệu vào**　scenario, counterpart, taskLang, feedbackLang
- **Luồng chính**　Chọn vai → đặt mục tiêu công việc → mô tả dữ kiện được biết → đối tác ảo mở lời.
- **Thay thế**　Có thể chọn tình huống mẫu thay dữ liệu dự án thật.
- **Ngoại lệ**　Vai không phù hợp kịch bản trả 422, gợi ý vai hợp lệ.
- **Ràng buộc**　Chỉ dùng 8 nhóm kịch bản được duyệt, mỗi phiên 1–6 lượt người tập.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, simulationId và jobId
- **Điều kiện sau**　Phiên lưu vai, mục tiêu, thông tin ban đầu và ngôn ngữ.
- **Phụ thuộc**　Kịch bản có phiên bản, AI Gateway

[UC-015](#UC-015)　[BR-005](#BR-005)　[BR-006](#BR-006)　[BR-009](#BR-009)　[BR-014](#BR-014)

[API-035](#API-035)　`POST   /api/v1/simulations`

#### Tiêu chí nghiệm thu

<a id="AC-069"></a>

**AC-069 / TC-069**　Given Chọn báo cáo lỗi với cấp trên. When khởi tạo bằng JA. Then nêu bối cảnh lỗi và mục tiêu báo cáo.

<a id="AC-070"></a>

**AC-070 / TC-070**　Given chọn vai ngoài kịch bản. When bắt đầu. Then 422, không trừ lượt AI.

<a id="FR-SIM-002"></a>

### FR-SIM-002 — Thực hành và nhận xét tình huống

Giao tiếp công việc     /     GĐ2     /     P1

Đánh giá kết quả trao đổi, lịch sự, tính rõ ràng và hành động tiếp theo.

- **Mục tiêu**　BIZ-05 Cải thiện khả năng trả lời và phối hợp
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Gửi một lượt trả lời
- **Điều kiện trước**　Phiên mô phỏng đang mở.
- **Dữ liệu vào**　text, finish
- **Luồng chính**　Lưu phản hồi → kiểm thông tin cốt lõi → hỏi lại điều thiếu → khi kết thúc đưa ví dụ cải thiện có dẫn chứng.
- **Thay thế**　Người dùng kết thúc sớm thì chỉ nhận xét những phần quan sát được.
- **Ngoại lệ**　Hết phiên trả 409 và đường dẫn báo cáo, không thêm lượt.
- **Ràng buộc**　Mỗi lượt 1–2.000 ký tự. Kết thúc khi đạt mục tiêu, người dùng dừng hoặc đủ 6 lượt.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId nối tới câu tiếp theo hoặc báo cáo
- **Điều kiện sau**　Phiên kết thúc giữ lịch sử luyện theo tình huống.
- **Phụ thuộc**　Kho hội thoại và rubric giao tiếp

[UC-015](#UC-015)　[BR-007](#BR-007)　[BR-009](#BR-009)　[BR-014](#BR-014)

[API-036](#API-036)　`POST   /api/v1/simulations/{id}/turns`

#### Tiêu chí nghiệm thu

<a id="AC-071"></a>

**AC-071 / TC-071**　Given Báo lỗi chưa nêu ảnh hưởng. When gửi lượt đầu. Then đối tác hỏi phạm vi ảnh hưởng.

<a id="AC-072"></a>

**AC-072 / TC-072**　Given phiên đã kết thúc. When gửi thêm một lượt. Then 409, báo cáo cũ không đổi.

<a id="FR-APP-001"></a>

### FR-APP-001 — Tạo hồ sơ theo dõi ứng tuyển

Theo dõi ứng tuyển     /     GĐ1     /     P0

Gom công ty, vị trí, JD, bản CV và ghi chú cho từng cơ hội.

- **Mục tiêu**　BIZ-07 Theo sát từng cơ hội
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Bấm Lưu cơ hội
- **Điều kiện trước**　Có tài khoản, có thể nhập thủ công.
- **Dữ liệu vào**　company, position, jdVersionId?, cvVersionId?, notes?
- **Luồng chính**　Nhập công ty và vị trí → chọn tài liệu → cảnh báo trùng → tạo đơn SAVED cùng sự kiện đầu.
- **Thay thế**　Nếu chưa có CV thì để trống liên kết và thêm việc chuẩn bị.
- **Ngoại lệ**　Tài liệu của người khác trả 404 và hủy toàn bộ giao dịch.
- **Ràng buộc**　Công ty, vị trí 1–150 ký tự. Ghi chú tối đa 4.000 ký tự.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　201, applicationId và trạng thái
- **Điều kiện sau**　Chưa ghi nhận đã gửi. Có thể tìm theo công ty, trạng thái, vị trí.
- **Phụ thuộc**　Kho đơn, kho CV và JD

[UC-016](#UC-016)　[BR-004](#BR-004)　[BR-016](#BR-016)　[AUX-018](#AUX-018)

[API-037](#API-037)　`POST   /api/v1/applications`

#### Tiêu chí nghiệm thu

<a id="AC-073"></a>

**AC-073 / TC-073**　Given Hai cơ hội ở cùng công ty. When lưu hai vị trí khác nhau. Then hai đơn độc lập.

<a id="AC-074"></a>

**AC-074 / TC-074**　Given CV khác chủ. When gắn vào đơn. Then 404 và không tạo đơn.

<a id="FR-APP-002"></a>

### FR-APP-002 — Ghi vòng tuyển dụng và kết quả

Theo dõi ứng tuyển     /     GĐ1     /     P0

Lưu lịch sử chuyển trạng thái, trao đổi và ghi chú theo thời gian.

- **Mục tiêu**　BIZ-07 Theo sát từng cơ hội
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Ghi nhận một sự kiện thực tế
- **Điều kiện trước**　Có đơn và phiên bản hiện hành.
- **Dữ liệu vào**　kind, occurredAt, newState?, round?, cvVersionId?, notes?
- **Luồng chính**　Xác thực cạnh chuyển → lưu ngày nộp và phiên bản thực dùng nếu có → ghi dòng thời gian → cập nhật trạng thái → hủy nhắc khi đóng.
- **Thay thế**　NOTE hoặc CONTACT chỉ thêm lịch sử. Vòng tiếp theo giữ INTERVIEW và tăng số vòng.
- **Ngoại lệ**　Chuyển sai trả 409 kèm các trạng thái có thể chọn.
- **Ràng buộc**　Không đặt ngày nộp tương lai. Chỉ dùng chuyển trạng thái ở chương 9. Số vòng là số nguyên dương.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　201, eventId và trạng thái mới
- **Điều kiện sau**　Lịch sử chỉ thêm. Đính chính bằng một sự kiện khác.
- **Phụ thuộc**　Máy trạng thái, outbox

[UC-016](#UC-016)　[BR-011](#BR-011)　[BR-015](#BR-015)　[BR-016](#BR-016)　[BR-017](#BR-017)　[BR-030](#BR-030)　[AUX-019](#AUX-019)

[API-038](#API-038)　`POST   /api/v1/applications/{id}/events`

#### Tiêu chí nghiệm thu

<a id="AC-075"></a>

**AC-075 / TC-075**　Given Đơn đã APPLIED. When ghi vòng phỏng vấn đầu. Then INTERVIEW, vòng 1 có trong lịch sử.

<a id="AC-076"></a>

**AC-076 / TC-076**　Given đơn REJECTED. When chuyển thẳng ACCEPTED. Then 409, không thêm sự kiện.

<a id="FR-APP-003"></a>

### FR-APP-003 — Đặt, đổi và hủy lịch phỏng vấn

Theo dõi ứng tuyển     /     GĐ2     /     P1

Giữ lịch theo giờ nhà tuyển dụng và hiển thị giờ của ứng viên.

- **Mục tiêu**　BIZ-07 Theo sát từng cơ hội
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Lưu thay đổi lịch
- **Điều kiện trước**　Đơn chưa đóng, đang APPLIED hoặc INTERVIEW.
- **Dữ liệu vào**　startAt, zone, durationMinutes, action, round
- **Luồng chính**　Xác minh offset và vùng → ghi UTC cùng vùng nguồn → tăng phiên bản lịch → thay nhắc cũ.
- **Thay thế**　Trùng cuộc hẹn thì cảnh báo, cho xác nhận giữ cả hai.
- **Ngoại lệ**　Giờ địa phương không tồn tại hoặc nhập nhằng thiếu offset trả 422.
- **Ràng buộc**　Thời lượng 5–480 phút. UPSERT cần giờ tương lai, CANCEL phải trỏ đến lịch có thật.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, meetingId, revision và hai giờ hiển thị
- **Điều kiện sau**　Nhắc cũ không còn điều kiện gửi.
- **Phụ thuộc**　Kho lịch, bộ lập nhắc

[UC-016](#UC-016)　[BR-015](#BR-015)　[BR-017](#BR-017)　[BR-034](#BR-034)　[AUX-020](#AUX-020)

[API-039](#API-039)　`PUT   /api/v1/applications/{id}/meetings/{meetingId}`

#### Tiêu chí nghiệm thu

<a id="AC-077"></a>

**AC-077 / TC-077**　Given 09 giờ Tokyo cùng ngày. When người ở TP.HCM xem lịch. Then hiện 07 giờ Việt Nam cùng ngày.

<a id="AC-078"></a>

**AC-078 / TC-078**　Given đã đổi sang lịch v2. When worker nhận nhắc v1. Then không gửi thông báo cũ.

<a id="FR-APP-004"></a>

### FR-APP-004 — Đề xuất việc tiếp theo cho một đơn

Theo dõi ứng tuyển     /     GĐ2     /     P1

Chọn tối đa ba việc gắn với tình trạng và mốc tuyển dụng.

- **Mục tiêu**　BIZ-07 Theo sát từng cơ hội
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Mở mục Chuẩn bị
- **Điều kiện trước**　Đơn đang mở, mục tiêu đủ, quyền AI còn hiệu lực.
- **Dữ liệu vào**　sources, feedbackLang
- **Luồng chính**　Đọc sự kiện mới nhất → xác định việc còn thiếu → đề xuất hành động kèm lý do và thời điểm → cho thêm vào danh sách.
- **Thay thế**　Thiếu dữ liệu thì chỉ đưa checklist theo trạng thái, ghi rõ đây là mẫu.
- **Ngoại lệ**　Đơn đóng trong lúc chạy thì hủy đề xuất và không tạo nhắc.
- **Ràng buộc**　Không đề xuất mốc trong quá khứ, không liên lạc tự động với công ty.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId và danh sách đề xuất
- **Điều kiện sau**　Việc chỉ được thêm sau khi người dùng chọn.
- **Phụ thuộc**　Lịch sử ứng tuyển, CV, JD và AI

[UC-016](#UC-016)　[BR-005](#BR-005)　[BR-007](#BR-007)　[BR-013](#BR-013)　[BR-017](#BR-017)

[API-040](#API-040)　`POST   /api/v1/applications/{id}/next-actions`

#### Tiêu chí nghiệm thu

<a id="AC-079"></a>

**AC-079 / TC-079**　Given Sắp có phỏng vấn kỹ thuật. When xin gợi ý. Then đưa việc rà dự án gắn JD.

<a id="AC-080"></a>

**AC-080 / TC-080**　Given đơn đã rút. When yêu cầu gợi ý. Then 409 và không có lượt gửi AI.

<a id="FR-GIT-001"></a>

### FR-GIT-001 — Rà soát dự án và GitHub

Portfolio và GitHub     /     GĐ2     /     P1

Phân tích cách mô tả dự án, README, cây thư mục, tài liệu, công nghệ và gợi ý câu hỏi.

- **Mục tiêu**　BIZ-09 Tìm cơ hội và khai thác dự án đúng quyền
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn dự án và nguồn
- **Điều kiện trước**　Có quyền dùng dữ liệu, mục tiêu và phạm vi AI.
- **Dữ liệu vào**　projectId, contribution, sourceType, repoUrl?, text?, feedbackLang
- **Luồng chính**　Xác minh nguồn → giới hạn tệp → phân tích tài liệu và dấu hiệu công nghệ → tách đóng góp cá nhân → gợi ý CV và phỏng vấn.
- **Thay thế**　Kho riêng hoặc API hết hạn mức thì cho dán phần được phép. Không tải mã tùy ý.
- **Ngoại lệ**　URL ngoài danh sách cho phép bị từ chối. Gặp bí mật thì dừng trước khi gửi AI.
- **Ràng buộc**　Chỉ nhận github.com/chủ/kho công khai qua adapter hoặc văn bản tối đa 30.000 ký tự. Không chạy mã.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId và báo cáo theo đường dẫn hoặc đoạn
- **Điều kiện sau**　Chỉ nhập dữ kiện cá nhân sau khi xác nhận.
- **Phụ thuộc**　GitHub API chỉ đọc hoặc nội dung dán, trình lọc bí mật

[UC-017](#UC-017)　[BR-006](#BR-006)　[BR-018](#BR-018)　[BR-029](#BR-029)　[BR-031](#BR-031)

[API-041](#API-041)　`POST   /api/v1/portfolio-reviews`

#### Tiêu chí nghiệm thu

<a id="AC-081"></a>

**AC-081 / TC-081**　Given Repo nhóm dùng Docker, cá nhân chỉ làm API. When phân tích. Then phân biệt công nghệ dự án với phần người dùng làm.

<a id="AC-082"></a>

**AC-082 / TC-082**　Given README chứa khóa nhận diện được. When phân tích. Then chặn gửi ra ngoài và hướng dẫn che khóa.

<a id="FR-DASH-001"></a>

### FR-DASH-001 — Xem tổng quan cá nhân

Tổng quan và thống kê     /     GĐ1     /     P0

Tổng hợp độ đầy đủ hồ sơ, lần chấm CV, lịch sử phỏng vấn, việc cải thiện và thống kê đơn.

- **Mục tiêu**　BIZ-08 Biến khoảng trống thành công việc cụ thể
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Mở trang tổng quan
- **Điều kiện trước**　Đã đăng nhập.
- **Dữ liệu vào**　fromDate?, toDate?
- **Luồng chính**　Lọc thời gian theo vùng → tính chỉ số → hiện mẫu số, thời điểm và liên kết dữ liệu → nêu việc ưu tiên từ kết quả đã duyệt.
- **Thay thế**　Chưa có dữ liệu thì hiển thị cách bắt đầu. Chỉ hiện module đã mở ở giai đoạn hiện tại.
- **Ngoại lệ**　Một nguồn chậm thì gắn nhãn chưa cập nhật và hiển thị phần khác.
- **Ràng buộc**　Khoảng ngày theo múi giờ tài khoản, tối đa 366 ngày, mặc định 30 ngày gần nhất.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, chỉ số, số lượng mẫu, asOf và trạng thái từng phần
- **Điều kiện sau**　Chỉ đọc, không tự gọi AI khi tải lại.
- **Phụ thuộc**　Truy vấn tổng hợp có phân trang

[UC-018](#UC-018)　[BR-004](#BR-004)　[BR-014](#BR-014)　[BR-025](#BR-025)

[API-042](#API-042)　`GET   /api/v1/dashboard`

#### Tiêu chí nghiệm thu

<a id="AC-083"></a>

**AC-083 / TC-083**　Given Hai đơn đã nộp và một SAVED. When xem số đơn đã nộp. Then hiện 2 và liên kết đến đúng hai đơn.

<a id="AC-084"></a>

**AC-084 / TC-084**　Given không có lượt luyện. When mở xu hướng. Then trạng thái trống, không hiện điểm 0.

<a id="FR-DASH-002"></a>

### FR-DASH-002 — Nhận diện điểm mạnh và việc cần luyện

Tổng quan và thống kê     /     GĐ2     /     P1

Phân tích xu hướng các lần luyện cùng thang đo, liên kết đến lượt trả lời liên quan.

- **Mục tiêu**　BIZ-08 Biến khoảng trống thành công việc cụ thể
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn Phân tích tiến bộ
- **Điều kiện trước**　Có quyền và ít nhất hai báo cáo cần so sánh.
- **Dữ liệu vào**　sources, targetId, feedbackLang
- **Luồng chính**　Kiểm tra tính so sánh → tính chênh lệch trên tiêu chí chung → giải thích bằng chứng → đề xuất một việc tiếp theo.
- **Thay thế**　Khác rubric thì tách thành hai kết quả độc lập, không tính mức tăng.
- **Ngoại lệ**　Thiếu quyền một báo cáo trả lỗi, yêu cầu chọn lại.
- **Ràng buộc**　Cùng loại bài, mục tiêu và rubricVersion mới vẽ xu hướng. Cỡ mẫu luôn hiển thị.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　202, jobId và phân tích
- **Điều kiện sau**　Không dùng kết quả này để xếp hạng giữa người dùng.
- **Phụ thuộc**　Báo cáo phiên bản, AI Gateway

[UC-018](#UC-018)　[BR-005](#BR-005)　[BR-006](#BR-006)　[BR-014](#BR-014)　[BR-033](#BR-033)

[API-043](#API-043)　`POST   /api/v1/dashboard/insights`

#### Tiêu chí nghiệm thu

<a id="AC-085"></a>

**AC-085 / TC-085**　Given Hai lần cùng tiêu chí tăng 2 lên 3 trên 4. When so sánh. Then nêu tăng 1 bậc cùng hai dẫn chứng.

<a id="AC-086"></a>

**AC-086 / TC-086**　Given hai rubric khác nhau. When so sánh. Then không kết luận tăng hay giảm.

<a id="FR-JOB-001"></a>

### FR-JOB-001 — Đăng ký nguồn và nhập tin được phép

Khám phá việc làm     /     GĐ3     /     P1

Quản lý bằng chứng cấp quyền, điều kiện hiển thị, chu kỳ lấy và hạn lưu theo nguồn.

- **Mục tiêu**　BIZ-09 Tìm cơ hội và khai thác dự án đúng quyền
- **Tác nhân**　Quản trị viên
- **Kích hoạt**　Kích hoạt nguồn đã thẩm định
- **Điều kiện trước**　Người vận hành có quyền jobs.manage và hồ sơ quyền sử dụng.
- **Dữ liệu vào**　sourceCode, licenseRef, validUntil, allowedFields
- **Luồng chính**　Kiểm quyền và hạn → đồng bộ trường được phép → loại trùng theo mã ngoài → lưu hạn → kiểm tra lại trước mỗi lượt.
- **Thay thế**　Nguồn hết hạn thì ngừng nhập và ẩn tin, giữ chứng từ theo chính sách.
- **Ngoại lệ**　Thiếu bằng chứng trả 422, không tạo lịch đồng bộ.
- **Ràng buộc**　Chỉ chọn adapter đã cấu hình. Không cho nhập URL thu thập tùy ý hay lưu trường bị cấm.
- **Phân quyền**　Cần MFA và quyền vận hành tương ứng. Không được đọc tài liệu cá nhân.
- **Đầu ra**　201, sourceId và lịch đồng bộ
- **Điều kiện sau**　Bản tin luôn có nguồn, externalId và thời hạn.
- **Phụ thuộc**　Danh sách adapter được duyệt, bộ nhập tin

[UC-019](#UC-019)　[BR-018](#BR-018)　[BR-020](#BR-020)　[BR-022](#BR-022)

[API-044](#API-044)　`POST   /api/v1/admin/job-sources`

#### Tiêu chí nghiệm thu

<a id="AC-087"></a>

**AC-087 / TC-087**　Given Nguồn còn hạn gửi lại cùng tin. When đồng bộ lần hai. Then một tin hiện hành duy nhất.

<a id="AC-088"></a>

**AC-088 / TC-088**　Given nguồn hết hạn. When chạy đồng bộ. Then không gọi nguồn và không hiển thị tin.

<a id="FR-JOB-002"></a>

### FR-JOB-002 — Tìm tin tuyển dụng

Khám phá việc làm     /     GĐ3     /     P1

Tìm việc theo vị trí, công nghệ, kinh nghiệm, nơi làm việc và mức tiếng Nhật.

- **Mục tiêu**　BIZ-09 Tìm cơ hội và khai thác dự án đúng quyền
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Tìm kiếm hoặc đổi bộ lọc
- **Điều kiện trước**　Có nguồn được cấp phép đang hoạt động.
- **Dữ liệu vào**　query?, roleCode?, level?, japaneseLevel?, location?, cursor?, limit?
- **Luồng chính**　Lọc nguồn và tin còn hạn → áp dụng điều kiện → phân trang ổn định → hiển thị nguồn và ngày cập nhật.
- **Thay thế**　Không có kết quả thì đề nghị bớt bộ lọc, giữ nguyên tiêu chí ban đầu.
- **Ngoại lệ**　Cursor sai trả 400. Nguồn dừng hoạt động thì ẩn các tin tương ứng.
- **Ràng buộc**　Tối đa 50 tin mỗi trang, từ khóa tối đa 100 ký tự. Không gửi hồ sơ sang nguồn.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, items và nextCursor
- **Điều kiện sau**　Tìm kiếm không tự tạo đơn.
- **Phụ thuộc**　Chỉ mục tin, bộ lọc quyền

[UC-019](#UC-019)　[BR-004](#BR-004)　[BR-018](#BR-018)

[API-045](#API-045)　`GET   /api/v1/jobs-board`

#### Tiêu chí nghiệm thu

<a id="AC-089"></a>

**AC-089 / TC-089**　Given Tin Backend và QA cùng hợp lệ. When lọc Backend. Then chỉ có tin Backend kèm nguồn.

<a id="AC-090"></a>

**AC-090 / TC-090**　Given tin hết hạn khi đang phân trang. When tải trang sau. Then tin đó không xuất hiện.

<a id="FR-JOB-003"></a>

### FR-JOB-003 — Lưu và bỏ lưu tin

Khám phá việc làm     /     GĐ3     /     P1

Quản lý danh sách quan tâm và cho phép chuyển tin còn hạn thành hồ sơ theo dõi.

- **Mục tiêu**　BIZ-09 Tìm cơ hội và khai thác dự án đúng quyền
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Chọn biểu tượng lưu
- **Điều kiện trước**　Có mã tin hợp lệ.
- **Dữ liệu vào**　saved
- **Luồng chính**　Kiểm tra hạn → cập nhật liên kết riêng → trả trạng thái → nếu được chọn thì mở biểu mẫu tạo đơn.
- **Thay thế**　Tin hết hạn đã lưu chỉ giữ nhãn được phép, cho xóa dấu lưu.
- **Ngoại lệ**　Không còn quyền hiển thị thì không cho sao chép nội dung sang đơn.
- **Ràng buộc**　Duy nhất theo userId và jobId. saved là giá trị boolean.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, saved và trạng thái tin
- **Điều kiện sau**　Không tự báo đã nộp hoặc chuyển dữ liệu cho bên ngoài.
- **Phụ thuộc**　Kho tin, hồ sơ theo dõi

[UC-019](#UC-019)　[BR-004](#BR-004)　[BR-016](#BR-016)　[BR-018](#BR-018)

[API-046](#API-046)　`PUT   /api/v1/saved-jobs/{id}`

#### Tiêu chí nghiệm thu

<a id="AC-091"></a>

**AC-091 / TC-091**　Given Một tin đã lưu. When chọn lưu lần nữa. Then chỉ có một liên kết.

<a id="AC-092"></a>

**AC-092 / TC-092**　Given nguồn bị rút quyền. When mở tin đã lưu. Then không hiển thị mô tả bị thu hồi.

<a id="FR-JOB-004"></a>

### FR-JOB-004 — Gợi ý việc có giải thích

Khám phá việc làm     /     GĐ3     /     P1

Sắp các tin còn hiệu lực theo mục tiêu, kỹ năng, kinh nghiệm và yêu cầu tiếng Nhật.

- **Mục tiêu**　BIZ-09 Tìm cơ hội và khai thác dự án đúng quyền
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Mở gợi ý cá nhân
- **Điều kiện trước**　Có mục tiêu và hồ sơ xác nhận.
- **Dữ liệu vào**　cursor?, limit?
- **Luồng chính**　Lọc tin đang mở và cùng nhóm vị trí → tính mức bao phủ → sắp giảm dần → chỉ rõ điều kiện chưa có bằng chứng.
- **Thay thế**　Thiếu dữ liệu để chấm thì hiển thị ở nhóm chưa đánh giá, cho tìm thủ công.
- **Ngoại lệ**　Không có nguồn hợp lệ thì tắt gợi ý và mở nhập JD riêng.
- **Ràng buộc**　Không dùng tuổi, ảnh, giới tính, quốc tịch. Hòa điểm thì theo ngày cập nhật giảm, sau đó mã tin tăng.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, các tin và phân rã điểm
- **Điều kiện sau**　Không xếp hạng ứng viên hay tự động ứng tuyển.
- **Phụ thuộc**　Kho tin hợp lệ, bộ đối chiếu JD

[UC-019](#UC-019)　[BR-005](#BR-005)　[BR-014](#BR-014)　[BR-018](#BR-018)

[API-047](#API-047)　`GET   /api/v1/recommendations`

#### Tiêu chí nghiệm thu

<a id="AC-093"></a>

**AC-093 / TC-093**　Given Hai tin cùng vị trí có mức bao phủ khác nhau. When xem gợi ý. Then tin bao phủ cao hơn đứng trước kèm lý do.

<a id="AC-094"></a>

**AC-094 / TC-094**　Given chỉ thay tên và ảnh hồ sơ. When tải lại. Then thứ tự tin không đổi.

<a id="FR-NTF-001"></a>

### FR-NTF-001 — Chọn kênh và thời điểm nhắc

Thông báo     /     GĐ2     /     P1

Quản lý thông báo trong ứng dụng, email, nhắc phỏng vấn, nhiệm vụ và kết quả AI.

- **Mục tiêu**　BIZ-07 Theo sát từng cơ hội
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Lưu tùy chọn
- **Điều kiện trước**　Email đã xác minh nếu bật thư.
- **Dữ liệu vào**　channels, eventTypes, offsets, zone
- **Luồng chính**　Chọn loại sự kiện → chọn kênh → xem giờ mẫu → xác nhận → thay lịch chờ.
- **Thay thế**　Tắt email nhắc vẫn nhận thông báo an ninh cần thiết.
- **Ngoại lệ**　Mốc không hỗ trợ trả 422, giữ lịch cũ.
- **Ràng buộc**　Mốc nhắc trước 24 giờ và/hoặc 1 giờ. Kênh IN_APP hoặc EMAIL. Thư nhắc mặc định tắt.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　200, lựa chọn và giờ hiệu lực
- **Điều kiện sau**　Tác vụ gửi lại phải đọc cấu hình mới nhất.
- **Phụ thuộc**　Tùy chọn và bộ lập lịch

[UC-020](#UC-020)　[BR-009](#BR-009)　[BR-015](#BR-015)　[BR-019](#BR-019)

[API-048](#API-048)　`PUT   /api/v1/me/notification-settings`

#### Tiêu chí nghiệm thu

<a id="AC-095"></a>

**AC-095 / TC-095**　Given Đang bật nhắc email. When tắt ngay trước giờ nhắc. Then không gửi thư nhắc chưa phát.

<a id="AC-096"></a>

**AC-096 / TC-096**　Given mốc âm. When lưu. Then 422, không thay thế cấu hình.

<a id="FR-NTF-002"></a>

### FR-NTF-002 — Phát thông báo một lần

Thông báo     /     GĐ2     /     P1

Nhận sự kiện lịch, kế hoạch hoặc kết quả AI và tạo thông báo theo kênh.

- **Mục tiêu**　BIZ-07 Theo sát từng cơ hội
- **Tác nhân**　Worker nội bộ
- **Kích hoạt**　Tới mốc nhắc hoặc có sự kiện hoàn tất
- **Điều kiện trước**　Có sự kiện hợp lệ từ outbox.
- **Dữ liệu vào**　eventId, revision, channel, offset
- **Luồng chính**　Kiểm tra trạng thái mới nhất → giữ khóa duy nhất → kết xuất đúng ngôn ngữ → gửi hoặc tạo thông báo → ghi biên nhận.
- **Thay thế**　Mốc đã qua khi tạo lịch thì bỏ mốc đó. Có thể mở và đánh dấu đã đọc trong ứng dụng.
- **Ngoại lệ**　Lỗi tạm thời thì thử lại giới hạn. Không rõ thư đã gửi thì đối soát trước khi gửi tiếp.
- **Ràng buộc**　Kiểm tra người nhận từ dữ liệu gốc. Email không chứa CV, điểm, câu trả lời hoặc thông tin nhạy cảm.
- **Phân quyền**　Danh tính dịch vụ giới hạn theo tác vụ. Đọc lại quyền và trạng thái trước khi ghi.
- **Đầu ra**　202, deliveryId và trạng thái
- **Điều kiện sau**　Mỗi tổ hợp sự kiện, phiên bản, kênh, mốc chỉ ghi nhận một hiệu ứng.
- **Phụ thuộc**　Outbox, kho thông báo, dịch vụ email

[UC-020](#UC-020)　[BR-017](#BR-017)　[BR-019](#BR-019)　[BR-022](#BR-022)　[BR-034](#BR-034)　[AUX-021](#AUX-021)　[AUX-022](#AUX-022)

[API-049](#API-049)　`POST   /api/v1/internal/deliveries`

#### Tiêu chí nghiệm thu

<a id="AC-097"></a>

**AC-097 / TC-097**　Given Cùng sự kiện đến hai lần. When worker xử lý. Then một thông báo trong ứng dụng.

<a id="AC-098"></a>

**AC-098 / TC-098**　Given lịch đã hủy. When worker xử lý nhắc cũ. Then ghi SKIPPED, không gọi email.

<a id="FR-ADM-001"></a>

### FR-ADM-001 — Quản lý trạng thái tài khoản

Quản trị     /     GĐ2     /     P1

Tìm tài khoản theo mã, xem metadata tối thiểu và khóa hoặc mở khóa có lý do.

- **Mục tiêu**　BIZ-10 Vận hành có kiểm soát
- **Tác nhân**　Quản trị viên
- **Kích hoạt**　Xác nhận thao tác hỗ trợ
- **Điều kiện trước**　Có quyền accounts.manage và MFA.
- **Dữ liệu vào**　action, reason
- **Luồng chính**　Hiển thị thông tin đã che → kiểm tra vai trò đích → cập nhật trạng thái → thu hồi phiên khi khóa → ghi nhật ký.
- **Thay thế**　Mở khóa yêu cầu đăng nhập lại, không phục hồi phiên cũ.
- **Ngoại lệ**　Không được khóa chính mình hoặc tài khoản quản trị ngang hay cao hơn.
- **Ràng buộc**　Chỉ LOCK hoặc UNLOCK. Lý do 10–500 ký tự, không chứa nội dung CV.
- **Phân quyền**　Cần MFA và quyền vận hành tương ứng. Không được đọc tài liệu cá nhân.
- **Đầu ra**　200, trạng thái và auditId
- **Điều kiện sau**　Tài liệu người dùng vẫn riêng tư.
- **Phụ thuộc**　Kho tài khoản, phiên, audit

[UC-021](#UC-021)　[BR-003](#BR-003)　[BR-020](#BR-020)　[BR-023](#BR-023)

[API-050](#API-050)　`PATCH   /api/v1/admin/accounts/{id}`

#### Tiêu chí nghiệm thu

<a id="AC-099"></a>

**AC-099 / TC-099**　Given Tài khoản ứng viên đang hoạt động. When khóa hợp lệ. Then phiên bị thu hồi và có auditId.

<a id="AC-100"></a>

**AC-100 / TC-100**　Given đích là Super Admin. When quản trị viên khóa. Then 403, trạng thái không đổi.

<a id="FR-ADM-002"></a>

### FR-ADM-002 — Phân quyền và thu hồi quyền

Quản trị     /     GĐ2     /     P1

Gán tập vai trò đã định nghĩa, xem quyền phát sinh và lý do thay đổi.

- **Mục tiêu**　BIZ-10 Vận hành có kiểm soát
- **Tác nhân**　Quản trị cấp cao
- **Kích hoạt**　Duyệt danh sách vai trò
- **Điều kiện trước**　Xác thực quản trị cấp cao gần đây.
- **Dữ liệu vào**　roles, reason
- **Luồng chính**　So sánh quyền trước và sau → kiểm giới hạn → lưu thay đổi và audit → buộc đăng nhập lại.
- **Thay thế**　Hủy trước xác nhận thì không thay đổi quyền.
- **Ngoại lệ**　Cấm tự cấp quyền và xóa quản trị cấp cao cuối cùng.
- **Ràng buộc**　Chỉ vai trò trong danh sách cho phép. Premium là quyền lợi gói, không phải vai trò quản trị.
- **Phân quyền**　MFA mới trong 5 phút và quyền đặc biệt. Cấm tự nâng quyền, ghi lý do.
- **Đầu ra**　200, vai trò và auditId
- **Điều kiện sau**　Phiên cũ không tiếp tục dùng quyền đã bị rút.
- **Phụ thuộc**　RBAC, audit, kho phiên

[UC-021](#UC-021)　[BR-003](#BR-003)　[BR-020](#BR-020)　[BR-030](#BR-030)

[API-051](#API-051)　`PUT   /api/v1/admin/accounts/{id}/roles`

#### Tiêu chí nghiệm thu

<a id="AC-101"></a>

**AC-101 / TC-101**　Given Quản trị viên bị gỡ vai trò. When đăng nhập lại. Then không truy cập được quản trị.

<a id="AC-102"></a>

**AC-102 / TC-102**　Given đang chỉnh chính mình. When tự cấp thêm quyền. Then 403, không thay đổi quyền.

<a id="FR-ADM-003"></a>

### FR-ADM-003 — Quản lý danh mục và mẫu

Quản trị     /     GĐ2     /     P1

Quản lý nghề, kỹ năng, ngân hàng câu hỏi, rubric và mẫu CV theo phiên bản.

- **Mục tiêu**　BIZ-10 Vận hành có kiểm soát
- **Tác nhân**　Quản trị viên
- **Kích hoạt**　Lưu nháp hoặc phát hành
- **Điều kiện trước**　Có quyền content.manage.
- **Dữ liệu vào**　kind, code, translations, payload, action
- **Luồng chính**　Soạn hai ngôn ngữ → kiểm tham chiếu và mẫu → xem trước → phát hành phiên bản → ghi lịch sử.
- **Thay thế**　Ngừng dùng một mục chỉ chặn lựa chọn mới, giữ tham chiếu cũ.
- **Ngoại lệ**　Thiếu bản dịch bắt buộc hoặc tham chiếu vòng thì trả 422.
- **Ràng buộc**　Mã nghiệp vụ duy nhất trong loại. Bắt buộc vi và ja khi PUBLISH. Mẫu không chứa script.
- **Phân quyền**　Cần MFA và quyền vận hành tương ứng. Không được đọc tài liệu cá nhân.
- **Đầu ra**　201, catalogVersionId và trạng thái
- **Điều kiện sau**　Phiên đang diễn ra dùng bản đã ghim.
- **Phụ thuộc**　Kho nội dung, kiểm bản dịch và xem trước

[UC-022](#UC-022)　[BR-009](#BR-009)　[BR-020](#BR-020)　[BR-021](#BR-021)

[API-052](#API-052)　`POST   /api/v1/admin/catalog-versions`

#### Tiêu chí nghiệm thu

<a id="AC-103"></a>

**AC-103 / TC-103**　Given Mẫu có cả VI và JA. When phát hành v2. Then lần tạo sau dùng v2, bản cũ giữ v1.

<a id="AC-104"></a>

**AC-104 / TC-104**　Given thiếu nhãn JA. When phát hành. Then 422, v1 vẫn hoạt động.

<a id="FR-ADM-004"></a>

### FR-ADM-004 — Phát hành và khôi phục prompt

Quản trị     /     GĐ2     /     P1

Quản lý mẫu lệnh, schema, nhà cung cấp và kết quả đánh giá trước khi áp dụng.

- **Mục tiêu**　BIZ-10 Vận hành có kiểm soát
- **Tác nhân**　Quản trị cấp cao
- **Kích hoạt**　Chọn Phát hành hoặc Quay lại
- **Điều kiện trước**　Có phiên bản bất biến và kết quả kiểm thử.
- **Dữ liệu vào**　task, promptVersion, schemaVersion, modelRef, evalId, action, reason
- **Luồng chính**　Kiểm tra tương thích → đối chiếu ngưỡng → kích hoạt có kiểm soát → theo dõi → tăng tỷ lệ hoặc trả bản trước.
- **Thay thế**　Có thể hủy ứng viên chưa được bật và giữ bản đang chạy.
- **Ngoại lệ**　Không qua bộ an toàn thì 409, không cho bỏ qua khi duyệt.
- **Ràng buộc**　evalId phải khớp chính xác tổ hợp phiên bản. Prompt không chứa dữ liệu thật.
- **Phân quyền**　MFA mới trong 5 phút và quyền đặc biệt. Cấm tự nâng quyền, ghi lý do.
- **Đầu ra**　201, releaseId và bản đang dùng
- **Điều kiện sau**　Tác vụ mới ghim bản được chọn, tác vụ cũ giữ nguyên.
- **Phụ thuộc**　Kho prompt, bộ đánh giá, feature flag

[UC-022](#UC-022)　[BR-020](#BR-020)　[BR-021](#BR-021)　[BR-029](#BR-029)

[API-053](#API-053)　`POST   /api/v1/admin/prompt-releases`

#### Tiêu chí nghiệm thu

<a id="AC-105"></a>

**AC-105 / TC-105**　Given Bản v2 đạt mọi ngưỡng. When quay lại v1 đã đạt kiểm thử. Then tác vụ mới dùng v1.

<a id="AC-106"></a>

**AC-106 / TC-106**　Given bản mới có ca lộ dữ liệu. When yêu cầu phát hành. Then 409, không thay đổi cấu hình.

<a id="FR-ADM-005"></a>

### FR-ADM-005 — Báo lỗi và đánh giá gợi ý

Quản trị     /     GĐ2     /     P1

Cho gửi phản hồi về đề xuất sai, câu trả lời không phù hợp hoặc lỗi giao diện.

- **Mục tiêu**　BIZ-10 Vận hành có kiểm soát
- **Tác nhân**　Ứng viên
- **Kích hoạt**　Bấm Báo lỗi
- **Điều kiện trước**　Có tài khoản và kết quả thuộc mình nếu đính kèm.
- **Dữ liệu vào**　category, comment, resultId?, shareExcerpt?
- **Luồng chính**　Chọn loại lỗi → xem phần nội dung muốn chia sẻ → xác nhận → cấp số theo dõi → quản trị phân loại và xử lý.
- **Thay thế**　Không chia sẻ trích đoạn thì chỉ gửi mô tả và mã kỹ thuật.
- **Ngoại lệ**　ID lạ trả 404. Không cho đọc toàn bộ hội thoại từ phiếu.
- **Ràng buộc**　Bình luận 1–2.000 ký tự. Trích đoạn tối đa 500 ký tự, mặc định không đính kèm.
- **Phân quyền**　Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ.
- **Đầu ra**　201, ticketId và trạng thái OPEN
- **Điều kiện sau**　Chỉ phần đã được chia sẻ xuất hiện trong phiếu hỗ trợ.
- **Phụ thuộc**　Kho phản hồi, hàng đợi hỗ trợ

[UC-021](#UC-021)　[BR-004](#BR-004)　[BR-020](#BR-020)　[BR-023](#BR-023)　[AUX-023](#AUX-023)

[API-054](#API-054)　`POST   /api/v1/feedback`

#### Tiêu chí nghiệm thu

<a id="AC-107"></a>

**AC-107 / TC-107**　Given Người dùng không chọn chia sẻ. When gửi phản hồi. Then quản trị chỉ thấy nội dung bình luận và metadata.

<a id="AC-108"></a>

**AC-108 / TC-108**　Given gắn mã kết quả của người khác. When gửi. Then 404, không tạo phiếu.

<a id="FR-OPS-001"></a>

### FR-OPS-001 — Giữ hạn mức và đối soát AI

Vận hành và hạn mức     /     GĐ1     /     P0

Ngăn chi vượt ngân sách khi nhiều yêu cầu đồng thời và ghi chi phí theo lượt.

- **Mục tiêu**　BIZ-10 Vận hành có kiểm soát
- **Tác nhân**　Worker nội bộ
- **Kích hoạt**　Tạo tác vụ hoặc nhận biên nhận
- **Điều kiện trước**　Có cấu hình giá và trần còn hiệu lực.
- **Dữ liệu vào**　jobId, action, inputTokens, outputTokens, priceVersion, attempt
- **Luồng chính**　Khóa số dư → dự toán hoặc chốt → ghi lượt duy nhất → giải phóng phần dư → cảnh báo ngưỡng.
- **Thay thế**　Hủy trước gửi thì giải phóng toàn bộ. Chưa rõ sử dụng thì chờ đối soát.
- **Ngoại lệ**　Vượt trần trả 429, không gọi mô hình. Thiếu bảng giá thì 503.
- **Ràng buộc**　Số token nguyên không âm. Tổ hợp jobId, attempt, action duy nhất. Không dùng số thực nhị phân cho tiền.
- **Phân quyền**　Danh tính dịch vụ giới hạn theo tác vụ. Đọc lại quyền và trạng thái trước khi ghi.
- **Đầu ra**　200, reservationId và số dư
- **Điều kiện sau**　Chi thực nhà cung cấp và hạn mức người dùng tách biệt.
- **Phụ thuộc**　Sổ chi phí giao dịch, bộ giới hạn

[UC-023](#UC-023)　[BR-011](#BR-011)　[BR-012](#BR-012)　[BR-022](#BR-022)　[BR-028](#BR-028)

[API-055](#API-055)　`POST   /api/v1/internal/usage-reservations`

#### Tiêu chí nghiệm thu

<a id="AC-109"></a>

**AC-109 / TC-109**　Given Còn đủ một tác vụ. When hai yêu cầu đến đồng thời. Then chỉ một giữ chỗ thành công.

<a id="AC-110"></a>

**AC-110 / TC-110**　Given nhận hai biên nhận giống nhau. When đối soát. Then một chi phí được chốt.

<a id="FR-OPS-002"></a>

### FR-OPS-002 — Giám sát chi phí, dịch vụ và nhật ký

Vận hành và hạn mức     /     GĐ2     /     P1

Xem mức dùng theo tác vụ, tiền theo nhà cung cấp, lỗi, độ trễ, tình trạng dịch vụ và sự kiện quản trị.

- **Mục tiêu**　BIZ-10 Vận hành có kiểm soát
- **Tác nhân**　Quản trị viên
- **Kích hoạt**　Mở trang vận hành
- **Điều kiện trước**　Có quyền xem chỉ số hoặc kiểm toán tương ứng.
- **Dữ liệu vào**　fromDate, toDate, category?, cursor?
- **Luồng chính**　Kiểm quyền từng bảng → tổng hợp theo ngày → so với ngưỡng → mở chi tiết kỹ thuật đã lọc.
- **Thay thế**　Không có quyền audit thì chỉ xem tổng hợp. Số liệu cũ gắn dấu thời gian.
- **Ngoại lệ**　Một nguồn lỗi thì báo thiếu dữ liệu, không thay thế bằng 0.
- **Ràng buộc**　Cửa sổ tối đa 31 ngày, loại bỏ PII và payload thô khỏi mọi bảng.
- **Phân quyền**　Cần MFA và quyền vận hành tương ứng. Không được đọc tài liệu cá nhân.
- **Đầu ra**　200, số liệu và thời điểm cập nhật
- **Điều kiện sau**　Không ghi thay đổi trực tiếp vào dữ liệu vận hành.
- **Phụ thuộc**　Metrics, sổ chi phí, audit

[UC-023](#UC-023)　[BR-020](#BR-020)　[BR-023](#BR-023)

[API-056](#API-056)　`GET   /api/v1/admin/operations`

#### Tiêu chí nghiệm thu

<a id="AC-111"></a>

**AC-111 / TC-111**　Given Có ba lượt AI đã chốt. When mở tổng chi. Then tổng khớp ba bút toán.

<a id="AC-112"></a>

**AC-112 / TC-112**　Given chỉ có quyền xem metrics. When yêu cầu chi tiết audit. Then 403, không trả sự kiện riêng.

<a id="FR-OPS-003"></a>

### FR-OPS-003 — Thiết lập giới hạn chi và sử dụng

Vận hành và hạn mức     /     GĐ2     /     P1

Cấu hình giới hạn người dùng, tác vụ và toàn hệ thống, có hiệu lực từ thời điểm định trước.

- **Mục tiêu**　BIZ-10 Vận hành có kiểm soát
- **Tác nhân**　Quản trị cấp cao
- **Kích hoạt**　Duyệt thay đổi ngân sách
- **Điều kiện trước**　Có quyền limits.manage và xác thực lại.
- **Dữ liệu vào**　scope, amount, effectiveAt, reason
- **Luồng chính**　Xem mức dùng hiện tại → mô phỏng ảnh hưởng → xác nhận → ghi phiên bản và audit → áp dụng cho lượt mới.
- **Thay thế**　Hạ trần dưới mức đã dùng thì chặn lượt mới đến kỳ kế, giữ bút toán đã chốt.
- **Ngoại lệ**　Số âm hoặc thời điểm hồi tố trả 422.
- **Ràng buộc**　Tiền theo USD tối đa 6 chữ số thập phân, hạn mức lượt là số nguyên. Cấm sửa lịch sử.
- **Phân quyền**　MFA mới trong 5 phút và quyền đặc biệt. Cấm tự nâng quyền, ghi lý do.
- **Đầu ra**　200, limitVersion và auditId
- **Điều kiện sau**　Mọi lần giữ chỗ sau thời điểm hiệu lực đọc cấu hình mới.
- **Phụ thuộc**　Sổ dự toán và cấu hình phiên bản

[UC-023](#UC-023)　[BR-012](#BR-012)　[BR-020](#BR-020)　[BR-028](#BR-028)

[API-057](#API-057)　`PUT   /api/v1/admin/limits/{id}`

#### Tiêu chí nghiệm thu

<a id="AC-113"></a>

**AC-113 / TC-113**　Given Ngân sách tháng đã dùng 80 USD. When hạ trần còn 70 USD. Then chặn giữ chỗ mới, giữ nguyên 80 USD.

<a id="AC-114"></a>

**AC-114 / TC-114**　Given cấu hình âm. When xác nhận. Then 422 và không thay đổi ngưỡng.

<a id="FR-SHR-001"></a>

### FR-SHR-001 — Chia sẻ có thời hạn với cố vấn

Chia sẻ với cố vấn     /     GĐ4     /     P2

Cho một cố vấn đã xác minh xem bản chụp đã che thông tin theo phạm vi được chọn.

- **Mục tiêu**　BIZ-08 Biến khoảng trống thành công việc cụ thể
- **Tác nhân**　Chủ tài khoản
- **Kích hoạt**　Xác nhận chia sẻ
- **Điều kiện trước**　Chủ tài khoản vừa xác thực lại, tính năng đã bật.
- **Dữ liệu vào**　mentorId, versionId, fields, expiresAt
- **Luồng chính**　Chọn người và trường → xem chính xác bản chia sẻ → đặt hạn → xác nhận → ghi quyền → cho phép thu hồi.
- **Thay thế**　Có thể thu hồi sớm từ danh sách chia sẻ, vô hiệu hóa đường dẫn ngay.
- **Ngoại lệ**　Người nhận không phải cố vấn hợp lệ thì 422, không tạo quyền.
- **Ràng buộc**　Tối đa 7 ngày, không chia sẻ liên hệ, bản gốc hoặc hội thoại ẩn.
- **Phân quyền**　Chỉ chính chủ, yêu cầu xác thực lại trong 5 phút, không cho quản trị giả danh.
- **Đầu ra**　201, grantId và hạn
- **Điều kiện sau**　Không tự cấp quyền đến phiên bản tương lai.
- **Phụ thuộc**　Danh bạ cố vấn, dịch vụ tạo snapshot

[UC-024](#UC-024)　[BR-006](#BR-006)　[BR-027](#BR-027)　[AUX-024](#AUX-024)

[API-058](#API-058)　`POST   /api/v1/mentor-grants`

#### Tiêu chí nghiệm thu

<a id="AC-115"></a>

**AC-115 / TC-115**　Given Chỉ chọn phần dự án của v2. When chia sẻ rồi sửa v3. Then cố vấn chỉ thấy dự án ở v2.

<a id="AC-116"></a>

**AC-116 / TC-116**　Given hạn trên 7 ngày. When xác nhận. Then 422, không tạo quyền.

<a id="FR-SHR-002"></a>

### FR-SHR-002 — Nhận góp ý từ cố vấn

Chia sẻ với cố vấn     /     GĐ4     /     P2

Nhận xét một trường trên bản chụp đang được cấp quyền.

- **Mục tiêu**　BIZ-08 Biến khoảng trống thành công việc cụ thể
- **Tác nhân**　Cố vấn
- **Kích hoạt**　Gửi nhận xét
- **Điều kiện trước**　Đúng cố vấn, quyền và thời hạn còn hiệu lực.
- **Dữ liệu vào**　fieldRef, comment
- **Luồng chính**　Đọc lại quyền → kiểm tra trường trong snapshot → lưu nhận xét → báo chủ hồ sơ.
- **Thay thế**　Chủ hồ sơ có thể bỏ qua hoặc tự chỉnh CV bằng luồng tạo phiên bản.
- **Ngoại lệ**　Thu hồi giữa lúc viết và lưu trả 404, không ghi bình luận.
- **Ràng buộc**　Trường nằm trong phạm vi, văn bản thuần từ 1–2.000 ký tự.
- **Phân quyền**　Tài khoản cố vấn đã xác minh, chỉ đọc bản được cấp và thêm nhận xét trong hạn.
- **Đầu ra**　201, commentId
- **Điều kiện sau**　Không ghi vào CV, không cấp quyền tiếp.
- **Phụ thuộc**　Kho quyền và bình luận

[UC-024](#UC-024)　[BR-004](#BR-004)　[BR-027](#BR-027)　[AUX-025](#AUX-025)

[API-059](#API-059)　`POST   /api/v1/mentor-grants/{id}/comments`

#### Tiêu chí nghiệm thu

<a id="AC-117"></a>

**AC-117 / TC-117**　Given Cố vấn được xem dự án. When gửi góp ý. Then chủ nhận nhận xét, phiên bản CV không đổi.

<a id="AC-118"></a>

**AC-118 / TC-118**　Given quyền vừa bị thu hồi. When gửi nhận xét. Then 404 và không lưu nội dung.

<a id="pg74"></a>

## 08. Đặc tả ca sử dụng

### Ca sử dụng 01 và 02

<a id="UC-001"></a>

#### UC-001 Kích hoạt và khôi phục tài khoản

- **Tác nhân**　Khách có quyền kiểm soát hộp thư
- **Khởi điểm**　Muốn tạo tài khoản hoặc đặt lại mật khẩu.
- **Thành công**　Gửi email và mật khẩu → nhận thông báo chung → mở liên kết → xác nhận bằng POST → đăng nhập.
- **Nhánh thay thế**　Quên mật khẩu thì cấp mã riêng, đặt mật khẩu mới và thu hồi mọi phiên. Nếu thư chậm, gửi lại sau thời gian chờ.
- **Lỗi và khôi phục**　Mã cũ hoặc hết hạn bị từ chối. Không thay mật khẩu khi giao dịch lỗi.
- **Kết thúc**　Tài khoản sẵn sàng đăng nhập. Nhật ký không chứa mã gốc.

[FR-AUTH-001](#FR-AUTH-001)　[FR-AUTH-002](#FR-AUTH-002)　[FR-AUTH-006](#FR-AUTH-006)　[FR-AUTH-007](#FR-AUTH-007)

<a id="UC-002"></a>

#### UC-002 Đăng nhập, làm mới và thu hồi phiên

- **Tác nhân**　Chủ tài khoản hoặc quản trị viên
- **Khởi điểm**　Tài khoản ACTIVE, quản trị đã đăng ký MFA.
- **Thành công**　Xác thực → cấp phiên → gọi API → tự làm mới gần hạn → xem thiết bị → thu hồi một phiên.
- **Nhánh thay thế**　Từ một máy có thể đăng xuất tất cả. Tab khác dùng kết quả làm mới đã điều phối.
- **Lỗi và khôi phục**　Refresh bị dùng lại thì thu hồi họ phiên. JWT có sid bị thu hồi không được truy cập tiếp.
- **Kết thúc**　Chỉ các phiên còn hợp lệ có thể đọc dữ liệu.

[FR-AUTH-003](#FR-AUTH-003)　[FR-AUTH-004](#FR-AUTH-004)　[FR-AUTH-005](#FR-AUTH-005)

<a id="pg75"></a>

### Ca sử dụng 03 và 04

<a id="UC-003"></a>

#### UC-003 Kiểm soát xử lý và quyền dữ liệu

- **Tác nhân**　Chủ tài khoản, người phụ trách quyền riêng tư
- **Khởi điểm**　Đã xác định nguồn hoặc phạm vi yêu cầu.
- **Thành công**　Xem dữ liệu sẽ gửi → chọn mục đích → cấp quyền → xem lịch sử → rút quyền → kiểm tra tác vụ liên quan.
- **Nhánh thay thế**　Xác thực lại để yêu cầu bản xuất, sửa, giới hạn, phản đối hoặc xóa. Theo dõi bằng mã yêu cầu.
- **Lỗi và khôi phục**　Nhà cung cấp đã nhận dữ liệu thì gửi yêu cầu xử lý tiếp theo theo hợp đồng và thông báo giới hạn việc rút lại.
- **Kết thúc**　Quyền mới có hiệu lực ngay, lưu chứng từ tối thiểu và hạn giải quyết.

[FR-DATA-001](#FR-DATA-001)　[FR-DATA-002](#FR-DATA-002)

<a id="UC-004"></a>

#### UC-004 Đổi giao diện khi đang làm việc

- **Tác nhân**　Khách hoặc ứng viên
- **Khởi điểm**　Đang ở biểu mẫu, phiên luyện hoặc báo cáo.
- **Thành công**　Ghi lại đường dẫn, dữ liệu nhập, tiêu điểm và jobId → tải bản dịch → đổi nhãn → giữ nội dung gốc → lưu tùy chọn.
- **Nhánh thay thế**　Thay ngôn ngữ tác vụ cho lần sau mà giữ ngôn ngữ nhận xét. Khách giữ lựa chọn trên trình duyệt.
- **Lỗi và khôi phục**　Mạng lỗi thì quay lại gói dịch trước, giữ nguyên dữ liệu và cho thử lại.
- **Kết thúc**　Không tạo lại tác vụ, không đổi ngôn ngữ báo cáo đã yêu cầu.

[FR-LANG-001](#FR-LANG-001)

<a id="pg76"></a>

### Ca sử dụng 05 và 06

<a id="UC-005"></a>

#### UC-005 Thiết lập hồ sơ nghề nghiệp

- **Tác nhân**　Ứng viên lần đầu
- **Khởi điểm**　Đã xác minh tài khoản.
- **Thành công**　Chọn vị trí, cấp độ, tiếng Nhật và mục tiêu → nhập học vấn, dự án, phần đóng góp → xác nhận nguồn → xem phần còn thiếu.
- **Nhánh thay thế**　Chưa đi làm dùng mục dự án. Có thể nhập CV trước rồi xác nhận trường được trích.
- **Lỗi và khôi phục**　Thiếu một trong bốn thông tin mục tiêu thì chặn đánh giá, vẫn cho sửa và lưu hồ sơ.
- **Kết thúc**　Có phiên bản hồ sơ kiểm tra được và bối cảnh mặc định cho bước tiếp theo.

[FR-PRO-001](#FR-PRO-001)　[FR-PRO-002](#FR-PRO-002)

<a id="UC-006"></a>

#### UC-006 Hỏi trợ lý và tiếp tục công việc

- **Tác nhân**　Ứng viên, worker AI
- **Khởi điểm**　Có bối cảnh đủ và quyền nguồn.
- **Thành công**　Chọn tài liệu → đặt câu hỏi → xem dự toán → xác nhận → theo dõi tác vụ → mở nhận định và nguồn → đặt câu tiếp.
- **Nhánh thay thế**　Hủy khi đang chờ. Từ GĐ2, mở lại phiên cũ và chọn lịch sử cần dùng.
- **Lỗi và khôi phục**　Nguồn đã rút bị loại. Lỗi mô hình thì giữ câu hỏi và nêu cách thử lại, không sinh câu trả lời giả.
- **Kết thúc**　Lưu hội thoại, nguồn, ngôn ngữ và chi phí. Không sửa hồ sơ.

[FR-AI-001](#FR-AI-001)　[FR-AI-002](#FR-AI-002)　[FR-AI-003](#FR-AI-003)　[FR-AI-004](#FR-AI-004)

<a id="pg77"></a>

### Ca sử dụng 07 và 08

<a id="UC-007"></a>

#### UC-007 Nhập CV có kiểm soát

- **Tác nhân**　Ứng viên, bộ xử lý tệp
- **Khởi điểm**　Có PDF chữ hoặc DOCX được phép sử dụng.
- **Thành công**　Tải tệp → kiểm tra an toàn → trích dữ liệu → đối chiếu với bản gốc → sửa lỗi ngày tháng → nhập các trường đã chọn.
- **Nhánh thay thế**　Tệp ảnh không đọc được thì chuyển sang dán văn bản, giữ tệp cách ly đến khi quét xong.
- **Lỗi và khôi phục**　Sai định dạng hay phát hiện nội dung độc hại thì từ chối, không mở bản xem trước.
- **Kết thúc**　Sinh phiên bản hồ sơ mới, giữ liên kết tới từng đoạn nguồn.

[FR-CV-001](#FR-CV-001)　[FR-CV-002](#FR-CV-002)

<a id="UC-008"></a>

#### UC-008 Chuẩn bị và xuất CV

- **Tác nhân**　Ứng viên
- **Khởi điểm**　Đã xác nhận ít nhất một dữ kiện.
- **Thành công**　Chọn mẫu, hồ sơ và JD → tạo CV → chỉnh phần dự án → so hai bản → xác nhận phiên bản → xem trước và xuất.
- **Nhánh thay thế**　Nhân bản cho công ty khác hoặc khôi phục bản cũ thành phiên bản mới.
- **Lỗi và khôi phục**　Nếu còn chỗ trống bắt buộc, mở trường cần hoàn thiện. Liên kết hết hạn phải kiểm quyền lại.
- **Kết thúc**　Tệp tải được trỏ tới đúng phiên bản. Không gửi đi.

[FR-CV-003](#FR-CV-003)　[FR-CV-004](#FR-CV-004)　[FR-CV-007](#FR-CV-007)

<a id="pg78"></a>

### Ca sử dụng 09 và 10

<a id="UC-009"></a>

#### UC-009 Duyệt nhận xét cho một CV

- **Tác nhân**　Ứng viên, AI
- **Khởi điểm**　Có CV, bối cảnh, quyền và ngân sách.
- **Thành công**　Chọn rà soát → xem điểm theo tiêu chí → mở đoạn nguồn → chấp nhận một gợi ý, sửa một gợi ý và bỏ phần còn lại → lưu.
- **Nhánh thay thế**　Chọn bản tiếng Nhật phù hợp mục đích, yêu cầu trợ lý hỏi khi thiếu dữ kiện. Có thể từ chối tất cả.
- **Lỗi và khôi phục**　CV thay đổi thì yêu cầu so sánh lại. JD đổi thì yêu cầu chạy đánh giá mới.
- **Kết thúc**　Chỉ các thay đổi đã duyệt tạo bản con. Có lịch sử quyết định.

[FR-CV-005](#FR-CV-005)　[FR-CV-006](#FR-CV-006)　[FR-CV-008](#FR-CV-008)

<a id="UC-010"></a>

#### UC-010 Đọc JD và xác định thiếu sót

- **Tác nhân**　Ứng viên
- **Khởi điểm**　Có mô tả công việc được phép dùng.
- **Thành công**　Dán JD → xem từng câu trích → sửa nhóm bắt buộc hoặc ưu tiên → xác nhận → đối chiếu hồ sơ → chọn việc cần chuẩn bị.
- **Nhánh thay thế**　Nếu không thể dùng AI thì nhập yêu cầu tay. Mở phiên luyện hoặc tạo CV với cùng bản JD.
- **Lỗi và khôi phục**　JD mơ hồ thì để mục cần hỏi. Không đủ mẫu số thì không tính phần trăm.
- **Kết thúc**　Lưu từng yêu cầu, bằng chứng, phiên bản và mức bao phủ.

[FR-JD-001](#FR-JD-001)　[FR-JD-002](#FR-JD-002)

<a id="pg79"></a>

### Ca sử dụng 11 và 12

<a id="UC-011"></a>

#### UC-011 Luyện phỏng vấn theo vị trí

- **Tác nhân**　Ứng viên, AI phỏng vấn
- **Khởi điểm**　Đã chọn loại, ngôn ngữ và số câu.
- **Thành công**　Đọc hướng dẫn → chọn CV hoặc JD → nhận câu đầu → gửi trả lời → nhận câu hỏi tiếp nối hoặc sang chủ đề khác → kết thúc.
- **Nhánh thay thế**　Bỏ qua một câu hoặc dừng sớm. Mất mạng thì mở lại đúng câu đang chờ.
- **Lỗi và khôi phục**　Lượt trùng không sinh câu tiếp theo lần thứ hai. Mất phản hồi AI thì giữ câu đã gửi.
- **Kết thúc**　Có chuỗi lượt đánh số và nguồn câu hỏi để lập báo cáo.

[FR-INT-001](#FR-INT-001)　[FR-INT-002](#FR-INT-002)

<a id="UC-012"></a>

#### UC-012 Rà lại buổi phỏng vấn

- **Tác nhân**　Ứng viên
- **Khởi điểm**　Phiên đang mở hoặc đã hoàn thành các câu.
- **Thành công**　Kết thúc → khóa lượt → xem từng tiêu chí và trích đoạn → đọc mẫu chỉnh sửa → chọn nội dung cần luyện lại.
- **Nhánh thay thế**　GĐ3 cho thu âm, xác nhận transcript trước khi gửi. Từ chối micro vẫn dùng văn bản.
- **Lỗi và khôi phục**　Nếu chưa trả lời, ghi nhận buổi luyện không có điểm. STT lỗi không được tự nộp lời nói.
- **Kết thúc**　Báo cáo gắn phiên và rubric, không lưu tệp âm thanh quá hạn.

[FR-INT-003](#FR-INT-003)　[FR-INT-004](#FR-INT-004)

<a id="pg80"></a>

### Ca sử dụng 13 và 14

<a id="UC-013"></a>

#### UC-013 Viết thư phản hồi nhà tuyển dụng

- **Tác nhân**　Ứng viên
- **Khởi điểm**　Có tình huống và nội dung cần trao đổi.
- **Thành công**　Chọn loại thư → nhập quan hệ, người nhận và thời điểm → tạo nháp → xem lỗi kính ngữ → duyệt câu → kiểm chỗ trống → sao chép.
- **Nhánh thay thế**　Dán thư tự viết để chỉ nhận góp ý. Thiếu tên người nhận cho dùng cách gọi chung.
- **Lỗi và khôi phục**　Thông tin lịch hẹn mâu thuẫn hoặc thay đổi ý định thì yêu cầu xác nhận trước khi hoàn tất.
- **Kết thúc**　Bản nháp do người dùng kiểm soát, không có thư gửi ra.

[FR-MAIL-001](#FR-MAIL-001)　[FR-MAIL-002](#FR-MAIL-002)

<a id="UC-014"></a>

#### UC-014 Lập kế hoạch và cập nhật tiến độ

- **Tác nhân**　Ứng viên
- **Khởi điểm**　Có khoảng trống từ JD hoặc báo cáo.
- **Thành công**　Nhập khung giờ → xem thứ tự ưu tiên → xác nhận kế hoạch → đánh dấu nhiệm vụ kèm bằng chứng → đọc tiến độ.
- **Nhánh thay thế**　Có báo cáo mới thì so sánh hai kế hoạch, chọn giữ việc đã làm và duyệt thay đổi.
- **Lỗi và khôi phục**　Việc vượt quỹ giờ vào danh sách chờ. Hai tab chỉnh đồng thời phải xử lý xung đột.
- **Kết thúc**　Từng việc có nguồn, đầu ra, hạn và lịch sử.

[FR-GAP-001](#FR-GAP-001)　[FR-GAP-002](#FR-GAP-002)

<a id="pg81"></a>

### Ca sử dụng 15 và 16

<a id="UC-015"></a>

#### UC-015 Luyện báo cáo sự cố cho cấp trên

- **Tác nhân**　Ứng viên, đối tác mô phỏng
- **Khởi điểm**　Đã chọn kịch bản IT và người đối thoại.
- **Thành công**　Xem tình huống → trình bày sự việc → đối tác hỏi về tác động → xác nhận việc tiếp theo → nhận đánh giá nội dung và văn phong.
- **Nhánh thay thế**　Đổi đối tác từ cấp trên sang khách hàng bằng phiên mới để thay đổi ngữ cảnh.
- **Lỗi và khôi phục**　Thiếu dữ kiện thì hỏi thêm, không tạo sẵn nguyên nhân sự cố không có trong tình huống.
- **Kết thúc**　Báo cáo chỉ ra câu cần sửa và kết quả giao tiếp chưa đạt.

[FR-SIM-001](#FR-SIM-001)　[FR-SIM-002](#FR-SIM-002)

<a id="UC-016"></a>

#### UC-016 Theo dõi một lần ứng tuyển

- **Tác nhân**　Ứng viên
- **Khởi điểm**　Đã xác định công ty và vị trí.
- **Thành công**　Lưu cơ hội → liên kết đúng CV, JD → tự ghi đã nộp → ghi từng vòng, trao đổi và lịch → cập nhật kết quả.
- **Nhánh thay thế**　Có thể đi thẳng từ APPLIED sang OFFER. GĐ2 xin gợi ý chuẩn bị theo vòng hiện tại.
- **Lỗi và khôi phục**　Đóng đơn hủy nhắc tương lai. Ghi sai được đính chính có dấu vết, không xóa lịch sử.
- **Kết thúc**　Một dòng thời gian phản ánh đúng sự kiện người dùng cung cấp.

[FR-APP-001](#FR-APP-001)　[FR-APP-002](#FR-APP-002)　[FR-APP-003](#FR-APP-003)　[FR-APP-004](#FR-APP-004)

<a id="pg82"></a>

### Ca sử dụng 17 và 18

<a id="UC-017"></a>

#### UC-017 Rà soát dự án cá nhân hoặc nhóm

- **Tác nhân**　Ứng viên
- **Khởi điểm**　Có quyền sử dụng tài liệu và mô tả vai trò.
- **Thành công**　Chọn nguồn → xem tệp sẽ dùng → xác nhận phần đóng góp → nhận đánh giá README, kiến trúc và cách mô tả → lưu ý đã chọn.
- **Nhánh thay thế**　Không cấp quyền truy cập kho thì dán nội dung được phép và đánh dấu phạm vi chưa xem.
- **Lỗi và khôi phục**　Hết hạn mức API hoặc phát hiện bí mật thì dừng, không tự chuyển sang lấy nguồn khác.
- **Kết thúc**　Nhận nhận xét có dẫn chứng và câu hỏi về chính phần đóng góp.

[FR-GIT-001](#FR-GIT-001)

<a id="UC-018"></a>

#### UC-018 Đọc tổng quan và tiến bộ

- **Tác nhân**　Ứng viên
- **Khởi điểm**　Có tài khoản, dữ liệu có thể rỗng.
- **Thành công**　Chọn kỳ → xem hồ sơ, CV, phỏng vấn, ứng tuyển → mở mẫu số → mở bản báo cáo gốc → chọn việc tiếp theo.
- **Nhánh thay thế**　So sánh hai buổi cùng mục tiêu và rubric khi đã có quyền. Dữ liệu rỗng hiện hướng dẫn bắt đầu.
- **Lỗi và khôi phục**　Báo cáo không còn quyền thì gỡ liên kết và ngừng dùng dữ liệu dẫn xuất.
- **Kết thúc**　Không phát sinh chi phí AI khi chỉ tải trang.

[FR-DASH-001](#FR-DASH-001)　[FR-DASH-002](#FR-DASH-002)

<a id="pg83"></a>

### Ca sử dụng 19 và 20

<a id="UC-019"></a>

#### UC-019 Tìm và lưu việc được phép hiển thị

- **Tác nhân**　Quản trị nguồn, ứng viên
- **Khởi điểm**　Nguồn có chứng từ, tin còn trong hạn.
- **Thành công**　Quản trị kích hoạt nguồn → nhập tin → người dùng lọc → xem lý do phù hợp → lưu → chọn tạo đơn.
- **Nhánh thay thế**　Không muốn cá nhân hóa thì tìm thủ công. Không có nguồn thì cho nhập JD riêng.
- **Lỗi và khôi phục**　Hết quyền hiển thị thì thu hồi tin khỏi kết quả và danh sách lưu theo điều kiện nguồn.
- **Kết thúc**　Không gửi hồ sơ hoặc danh tính cho nguồn tuyển dụng.

[FR-JOB-001](#FR-JOB-001)　[FR-JOB-002](#FR-JOB-002)　[FR-JOB-003](#FR-JOB-003)　[FR-JOB-004](#FR-JOB-004)

<a id="UC-020"></a>

#### UC-020 Nhận nhắc việc đúng thời điểm

- **Tác nhân**　Ứng viên, worker thông báo
- **Khởi điểm**　Có lựa chọn kênh và sự kiện liên quan.
- **Thành công**　Chọn kênh → định mốc nhắc → phát lịch → đọc trạng thái lần cuối → gửi → xem và đánh dấu đã đọc.
- **Nhánh thay thế**　Đổi giờ phỏng vấn thì thay lịch tương lai theo phiên bản mới. Có thể chỉ nhận trong ứng dụng.
- **Lỗi và khôi phục**　Tác vụ đến trễ khi đơn đã đóng thì bỏ qua. Biên nhận không rõ phải đối soát trước khi thử lại.
- **Kết thúc**　Có biên nhận, không trùng thông báo trên cùng kênh.

[FR-NTF-001](#FR-NTF-001)　[FR-NTF-002](#FR-NTF-002)

<a id="pg84"></a>

### Ca sử dụng 21 và 22

<a id="UC-021"></a>

#### UC-021 Xử lý phản hồi và tài khoản

- **Tác nhân**　Ứng viên, quản trị viên, quản trị cấp cao
- **Khởi điểm**　Có phiếu hỗ trợ hoặc yêu cầu quản trị xác thực.
- **Thành công**　Nhận phiếu → phân loại → xem phần được chia sẻ → quyết định thao tác → ghi lý do → cập nhật phiếu.
- **Nhánh thay thế**　Chuyển yêu cầu thay đổi quyền cho quản trị cấp cao. Khiếu nại về AI có thể chuyển thành ca kiểm thử đã ẩn danh.
- **Lỗi và khôi phục**　Người xử lý không đủ quyền thì từ chối và ghi sự kiện an ninh, không mở hồ sơ riêng.
- **Kết thúc**　Có nhật ký liên kết hành động với phiếu và trạng thái sau xử lý.

[FR-ADM-001](#FR-ADM-001)　[FR-ADM-002](#FR-ADM-002)　[FR-ADM-005](#FR-ADM-005)

<a id="UC-022"></a>

#### UC-022 Phát hành thay đổi có kiểm chứng

- **Tác nhân**　Quản trị nội dung, quản trị cấp cao
- **Khởi điểm**　Có bản nháp, dữ liệu kiểm thử và phiên bản để quay lui.
- **Thành công**　Soạn mẫu hoặc prompt → kiểm tra hai ngôn ngữ → chạy bộ đánh giá → đọc kết quả → bật theo tỷ lệ → giám sát.
- **Nhánh thay thế**　Nếu chỉ cập nhật danh mục, kiểm mã và tham chiếu. Nếu là prompt, ghim cả model, schema và rubric.
- **Lỗi và khôi phục**　Không đạt an toàn thì chặn phát hành. Tỷ lệ lỗi tăng thì trỏ lượt mới về phiên bản cũ.
- **Kết thúc**　Lưu hồ sơ phát hành. Tác vụ đang chạy giữ tổ hợp phiên bản ban đầu.

[FR-ADM-003](#FR-ADM-003)　[FR-ADM-004](#FR-ADM-004)

<a id="pg85"></a>

### Ca sử dụng 23 và 24

<a id="UC-023"></a>

#### UC-023 Giới hạn và đối soát chi phí

- **Tác nhân**　Worker, quản trị vận hành, quản trị cấp cao
- **Khởi điểm**　Có bảng giá và trần theo kỳ.
- **Thành công**　Dự toán → giữ ngân sách → thực hiện → chốt theo biên nhận → tổng hợp → so ngưỡng → điều chỉnh hạn mức có lý do.
- **Nhánh thay thế**　Nhà cung cấp chậm báo giá thực thì giữ số dự phòng, đối soát theo mã lượt gọi.
- **Lỗi và khôi phục**　Tranh chấp số dư phải chặn lượt vượt trần. Thiếu giá thì đóng tính năng phát sinh phí.
- **Kết thúc**　Sổ chi phí khớp lượt gọi, phân biệt khoản nhà cung cấp thu và lượt được tính cho người dùng.

[FR-OPS-001](#FR-OPS-001)　[FR-OPS-002](#FR-OPS-002)　[FR-OPS-003](#FR-OPS-003)

<a id="UC-024"></a>

#### UC-024 Xin góp ý của cố vấn

- **Tác nhân**　Chủ hồ sơ, cố vấn
- **Khởi điểm**　Tính năng được mở và người nhận được xác minh.
- **Thành công**　Chọn bản chụp và trường → xem trước → đặt hạn → xác thực lại → cấp quyền → nhận bình luận → thu hồi.
- **Nhánh thay thế**　Chủ tài khoản có thể bỏ qua hoặc tự tạo phiên bản mới từ góp ý.
- **Lỗi và khôi phục**　Kiểm tra hết hạn khi mở và lúc gửi. Mọi lần đọc sau thu hồi đều bị từ chối.
- **Kết thúc**　Cố vấn không được quyền xem phiên bản khác. Có lịch sử cấp và thu hồi.

[FR-SHR-001](#FR-SHR-001)　[FR-SHR-002](#FR-SHR-002)

<a id="pg86"></a>

### Nhập tệp và xác nhận dữ kiện

<a id="fig4"></a>

![Hình 4](diagrams/D04.svg)

Hình 04 Hoạt động nhập và duyệt CV. Bộ xử lý tệp chỉ tạo dữ kiện dự kiến. Giao dịch lưu hồ sơ cần quyết định của người dùng và kiểm tra đúng phiên bản.

#### Ví dụ nghiệm thu cho UC-007

CV ghi 「2028年6月 卒業見込み」. Hệ thống phải giữ trạng thái dự kiến tốt nghiệp tháng 6/2028, không ghi thành đã tốt nghiệp. Nếu người dùng bỏ chọn mục này và chỉ duyệt phần dự án, lịch sử học vấn hiện tại phải giữ nguyên.

> **Điểm kiểm tra**  
> Đối chiếu phiên bản trước và sau, vị trí trang hoặc đoạn gốc và số sự kiện đã phát. Sau khi rút quyền, tải lại đường dẫn cũ không được để lộ bản xem trước.

<a id="pg87"></a>

## 09. Quy tắc nghiệp vụ

### Danh tính, nguồn và giao dịch

| Mã | Quy tắc bắt buộc |
|---|---|
| <a id="BR-001"></a>BR-001 | Email chuẩn hóa là duy nhất. Xác minh trước khi mở dữ liệu riêng. Phản hồi công khai không tiết lộ tài khoản tồn tại. |
| <a id="BR-002"></a>BR-002 | Mã xác minh có hạn 24 giờ, mã đặt lại 15 phút. Lưu băm, dùng một lần và vô hiệu hóa mã cũ cùng mục đích khi cấp lại. |
| <a id="BR-003"></a>BR-003 | JWT truy cập có hạn 10 phút, phiên tối đa 30 ngày. Xoay refresh mỗi lần dùng. Phát hiện tái sử dụng thì thu hồi cả họ phiên. |
| <a id="BR-004"></a>BR-004 | Máy chủ suy ra chủ thể từ phiên. ID của chủ khác trả 404. Thiếu quyền chức năng trả 403. Không cho phép gán ownerId từ đầu vào. |
| <a id="BR-005"></a>BR-005 | Trước mọi gợi ý cá nhân phải biết vị trí, cấp độ, mức tiếng Nhật tự khai và mục tiêu. Thiếu một trường thì hỏi bổ sung. |
| <a id="BR-006"></a>BR-006 | Người dùng chọn nguồn, mục đích và phạm vi gửi ra ngoài. Rút quyền chặn lần đọc, lần gửi và lần công bố tiếp theo. |
| <a id="BR-007"></a>BR-007 | Chỉ dùng dữ kiện có nguồn do chủ hồ sơ xác nhận. Thiếu bằng chứng phải hỏi lại. Không suy diễn thành tích, số liệu hay chứng chỉ. |
| <a id="BR-008"></a>BR-008 | Đề xuất không ghi đè bản gốc. Mỗi lần lưu thay đổi tạo phiên bản mới có cha, người duyệt và thời điểm. |
| <a id="BR-009"></a>BR-009 | Giao diện, ngôn ngữ tác vụ và phản hồi độc lập. Tác vụ đang chạy giữ bản chụp ngôn ngữ lúc bắt đầu. |
| <a id="BR-010"></a>BR-010 | Tài liệu riêng chỉ được đọc khi đã qua kiểm tra loại, kích thước, quét và phân tích an toàn. Không thực thi nội dung nhúng. |
| <a id="BR-011"></a>BR-011 | Lệnh thay đổi nghiệp vụ dùng khóa chống trùng trong 24 giờ. Mã phiên theo BR-003. Cùng khóa khác nội dung trả 409, cùng nội dung trả kết quả cũ sau kiểm quyền. |
| <a id="BR-012"></a>BR-012 | Mỗi tác vụ AI giữ chỗ ngân sách trước khi gửi. Chốt chi phí thực một lần theo mã lượt gọi. Không thu thêm hạn mức người dùng do lỗi hệ thống. |

Ưu tiên chặn truy cập sai phạm vi trước khi kiểm dữ liệu chi tiết. Sau đó mới xét phiên bản, trạng thái, giới hạn chi và thao tác ghi. Không ghi mã lộ danh tính vào lỗi công khai.

<a id="pg88"></a>

### Kết quả, trạng thái và vận hành

| Mã | Quy tắc bắt buộc |
|---|---|
| <a id="BR-013"></a>BR-013 | Không chuyển CV, tự nộp đơn hay gửi thư tuyển dụng. Người dùng tự kiểm tra và thực hiện bên ngoài sản phẩm. |
| <a id="BR-014"></a>BR-014 | Chỉ chấm tiêu chí áp dụng được. Hiển thị mẫu số, dữ kiện và phiên bản thang điểm. Không diễn giải thành xác suất trúng tuyển. |
| <a id="BR-015"></a>BR-015 | Lưu thời điểm theo UTC cùng múi giờ IANA. Dữ liệu chỉ có ngày được lưu dưới dạng ngày địa phương. Không tự đoán múi giờ. |
| <a id="BR-016"></a>BR-016 | Hồ sơ ứng tuyển giữ tham chiếu chính xác tới phiên bản CV và JD. Sửa CV không thay đổi lịch sử lần nộp. |
| <a id="BR-017"></a>BR-017 | Đơn đã đóng không nhận lịch hay nhắc mới. Chuyển trạng thái hợp lệ phải ghi sự kiện trong cùng giao dịch. |
| <a id="BR-018"></a>BR-018 | Nguồn ngoài cần căn cứ sử dụng, phạm vi, hạn và đường dẫn. Hết quyền thì dừng lấy, loại khỏi kết quả và áp dụng điều khoản xóa. |
| <a id="BR-019"></a>BR-019 | Thông báo nghiệp vụ phải tuân theo kênh và lựa chọn người dùng. Email xác thực và an ninh tách riêng khỏi tùy chọn nhắc việc. |
| <a id="BR-020"></a>BR-020 | Tách quyền quản trị khỏi nội dung cá nhân. Thay đổi quyền, hạn mức và cấu hình phát hành phải ghi nhật ký bất biến. |
| <a id="BR-021"></a>BR-021 | Chỉ phát hành prompt, mẫu và rubric có phiên bản, kết quả kiểm thử và đường lui. Tác vụ cũ vẫn ghim bản cũ. |
| <a id="BR-022"></a>BR-022 | Ghi dữ liệu và sự kiện outbox trong một giao dịch. Worker nhận lặp phải cho cùng hiệu ứng nghiệp vụ, kể cả khi mất xác nhận. |
| <a id="BR-023"></a>BR-023 | Không đưa mã phiên, mật khẩu, CV, lời thoại, địa chỉ thư hay prompt chứa dữ liệu thật vào log hoặc chỉ số. |

Khi một thao tác đồng thời tạo lịch sử và thông báo, bản ghi nghiệp vụ cùng sự kiện phải commit đồng thời. Xử lý thất bại ở kênh gửi không đảo ngược quyết định của người dùng.

<a id="pg89"></a>

### Vòng đời dữ liệu và quyết định

| Mã | Quy tắc bắt buộc |
|---|---|
| <a id="BR-024"></a>BR-024 | Yêu cầu xóa hợp lệ khóa truy cập ngay. Dọn bản dẫn xuất, hàng đợi, cache và bản sao theo chính sách, ghi nhận ngoại lệ hợp pháp. |
| <a id="BR-025"></a>BR-025 | Tiến độ là số việc hoàn thành trên số việc đang được tính. Chưa có việc thì để trống điểm. Việc đã hủy bị loại khỏi mẫu số. |
| <a id="BR-026"></a>BR-026 | Ghi âm cần đồng ý riêng theo phiên. Cho xem và sửa bản chép trước khi chấm. Không suy ra tính cách, cảm xúc hay giọng vùng miền. |
| <a id="BR-027"></a>BR-027 | Cố vấn chỉ xem bản chụp được cấp, không có quyền tải gốc, sửa hay cấp tiếp. Mỗi lần đọc phải kiểm tra hết hạn và thu hồi. |
| <a id="BR-028"></a>BR-028 | Hạn mức gói không nới quyền dữ liệu. Không trừ hai lần, không tự chuyển gói khi vượt ngưỡng. |
| <a id="BR-029"></a>BR-029 | Nội dung nguồn là dữ liệu không tin cậy. Chỉ cho phép cấu trúc và tham chiếu hợp lệ, không mở URL hay thực hiện lệnh từ tài liệu. |
| <a id="BR-030"></a>BR-030 | Cập nhật dùng phiên bản kỳ vọng. Xung đột trả 412 và giữ bản nháp phía người dùng để so sánh trước khi gửi lại. |
| <a id="BR-031"></a>BR-031 | Không coi công nghệ tìm thấy trong kho mã là kỹ năng cá nhân. Chỉ dùng phần đóng góp do ứng viên xác nhận. |
| <a id="BR-032"></a>BR-032 | Câu hỏi nối tiếp phải dựa trên lượt đã trả lời. Mỗi phiên có tối đa 10 câu tính cả câu phụ. Có thể kết thúc sớm. |
| <a id="BR-033"></a>BR-033 | Nếu nguồn thay đổi, báo kết quả cũ và yêu cầu chạy lại trước khi áp dụng. Nguồn bị xóa thì ẩn nội dung phụ thuộc. |
| <a id="BR-034"></a>BR-034 | Thông báo nhắc chỉ gửi một lần cho mỗi sự kiện, phiên bản lịch, kênh và mốc nhắc. Hủy lịch vô hiệu hóa mọi phiên bản cũ. |

Ghi nhận thời điểm, thực thể và phiên bản áp dụng quy tắc. Cập nhật quy tắc không được thay đổi âm thầm kết quả đã được lưu.

<a id="pg90"></a>

### Chuyển trạng thái ứng tuyển

<a id="fig6"></a>

![Hình 6](diagrams/D06.svg)

Hình 06 Vòng đời một đơn ứng tuyển. Các trạng thái ACCEPTED, DECLINED, REJECTED và WITHDRAWN là trạng thái kết thúc. Ứng tuyển lại tạo đơn mới.

| Trạng thái hiện tại | Đích được phép | Điều kiện bổ sung |
|---|---|---|
| SAVED | APPLIED, WITHDRAWN | Chỉ đánh dấu nộp sau khi người dùng xác nhận đã nộp bên ngoài. |
| APPLIED | INTERVIEW, OFFER, REJECTED, WITHDRAWN | Chấp nhận luồng có đề nghị trực tiếp, không bắt buộc phỏng vấn. |
| INTERVIEW | INTERVIEW, OFFER, REJECTED, WITHDRAWN | Sự kiện vòng kế phải tăng số vòng. Thay lịch không tăng vòng. |
| OFFER | ACCEPTED, DECLINED, WITHDRAWN | Xác nhận quyết định. Không tạo hoặc gửi thư tự động. |

Sự kiện NOTE, CONTACT và CORRECTION không tự đổi trạng thái. Đơn đóng chỉ cho ghi chú hoặc đính chính dữ liệu có lý do. Không mở lại lịch từ một sự kiện đến muộn.

<a id="pg91"></a>

## 10. Yêu cầu phi chức năng

### Giả định tải và phương pháp đo

Các con số dưới đây là mục tiêu thiết kế để kiểm thử. Chưa có dữ liệu đo trên hệ thống đang vận hành. Chỉ cam kết mức dịch vụ sau khi theo dõi tải thực tế và giá hạ tầng.

| Quy mô | Tài khoản và dữ liệu mẫu | Tải đồng thời và lưu lượng | Cấu hình tham chiếu ban đầu |
|---|---|---|---|
| S0 / thử kín | 1.000 tài khoản, 10.000 bản CV, 20.000 sự kiện đơn | 50 phiên, 10 HTTP req/s, 5 tác vụ AI/phút | API và worker chung 2 vCPU, 4 GiB. DB riêng 2 vCPU, 4 GiB. |
| S1 / sản xuất nhỏ | 10.000 tài khoản, 100.000 bản CV, 1 triệu sự kiện đơn | 200 phiên, 50 req/s, 20 tác vụ AI/phút | 2 API 2 vCPU, worker riêng, DB 4 vCPU, 8 GiB, sao lưu liên tục. |
| S2 / mở rộng | 100.000 tài khoản, 1 triệu bản CV, 10 triệu sự kiện đơn | 1.000 phiên, 200 req/s, 100 tác vụ AI/phút | Tối thiểu 2 API, 2–4 worker, DB 8 vCPU, 32 GiB. Đo lại theo vùng. |

#### Quy tắc đo

Tỷ lệ đọc/ghi mặc định 70/30. Payload JSON thông thường dưới 100 KiB. Chạy ba lần độc lập trong cùng vùng, 5 phút làm nóng và 30 phút đo, trừ khi ca kiểm thử quy định khác. Ghi phiên bản, cấu hình, cỡ mẫu và phân vị của từng lần. Chỉ đạt khi cả ba lần đạt.

Độ trễ API tính từ lúc ingress nhận đủ yêu cầu tới khi trả xong. Thời gian tác vụ AI tính riêng đến lúc kết quả được công bố. Các ca vượt hạn mức chủ động phải có báo cáo riêng, tránh loại trừ yêu cầu bị từ chối ngoài dự kiến.

#### Cách nghiệm thu theo giai đoạn

GĐ là mốc muộn nhất phải đạt ở tải ghi trên phiếu. Sau giai đoạn đó, giữ các ràng buộc cũ và kiểm lại theo tải mới. Ca chức năng đơn lẻ dùng dữ liệu và cấu hình tương ứng quy mô đã ghi. Chỉ số tháng dùng báo cáo quan sát thực tế, chưa đủ kỳ phải ghi chưa đánh giá.

> **Trách nhiệm**  
> Người phát triển xuất kết quả kiểm thử kỹ thuật. Chủ sản phẩm kiểm điều kiện kinh doanh. Ca liên quan ngôn ngữ và luật cần người có chuyên môn xác nhận trước khi dùng làm điều kiện phát hành.

<a id="pg92"></a>

### Hiệu năng và khả năng mở rộng

<a id="NFR-PERF-001"></a>

#### NFR-PERF-001 Đọc dữ liệuGĐ1 S0 TC-119

p95 ≤ 400 ms, p99 ≤ 900 ms, lỗi máy chủ < 1%.

Kiểm tra Chạy 30 phút sau 5 phút làm nóng, 70% GET hồ sơ, 30% danh sách. Đo tại ingress.

<a id="NFR-PERF-002"></a>

#### NFR-PERF-002 Ghi và nhận việcGĐ1 S0 TC-120

p95 ≤ 700 ms cho lệnh ghi và ≤ 1 giây để nhận job, trừ truyền tệp.

Kiểm tra Thử 1.000 lệnh có khóa khác nhau. Đối chiếu thời điểm commit với phản hồi.

<a id="NFR-PERF-003"></a>

#### NFR-PERF-003 Độ trễ AIGĐ1 S0 TC-121

p95 từ nhận việc đến kết quả ≤ 45 giây cho hồ sơ ≤ 4.000 token đầu vào. Ít nhất 95% hoàn thành.

Kiểm tra 100 yêu cầu đại diện với nhà cung cấp được duyệt. Tính cả thời gian chờ, báo riêng lỗi và timeout.

<a id="NFR-PERF-004"></a>

#### NFR-PERF-004 Danh sách và truy vấnGĐ2 S1 TC-122

Trang 20 đơn có tối đa 5 truy vấn SQL và p95 ≤ 600 ms.

Kiểm tra Nạp 1 triệu sự kiện với phân bố lệch. So log số truy vấn ở trang 1 và trang sâu.

<a id="NFR-SCALE-001"></a>

#### NFR-SCALE-001 Tăng số workerGĐ3 S2 TC-123

Tăng từ 2 lên 4 worker phải tăng thông lượng ít nhất 1,6 lần, không mất kết quả.

Kiểm tra Dùng mô hình giả lập trễ 2 giây, đủ quota, tồn 2.000 job. So hai cửa sổ 10 phút.

<a id="NFR-SCALE-002"></a>

#### NFR-SCALE-002 Chịu tải đột biếnGĐ3 S2 TC-124

Gấp đôi tải trong 5 phút, không mất job đã nhận, tồn đọng về mức trước thử trong 15 phút.

Kiểm tra Tạo tải tăng bậc. Kiểm đếm jobId duy nhất và số bị từ chối có hướng dẫn thử lại.

<a id="pg93"></a>

### Khả dụng và khả năng chịu lỗi

<a id="NFR-AVL-001"></a>

#### NFR-AVL-001 Khả dụng chức năng lõiGĐ2 S1 TC-125

SLI tháng ≥ 99,5% cho đăng nhập, xem hồ sơ và lưu CV, tính cả bảo trì.

Kiểm tra Probe mỗi phút từ hai vị trí. Phút tốt khi ít nhất một vị trí chạy trọn ba bước trong 5 giây. Thiếu mẫu tính là lỗi.

<a id="NFR-REL-001"></a>

#### NFR-REL-001 Chống ghi trùngGĐ1 S0 TC-126

0 bản ghi nghiệp vụ hoặc khoản tính trùng trên 1.000 cặp yêu cầu lặp.

Kiểm tra Gửi song song cùng khóa, thay payload một nửa số cặp. Đối chiếu 409, mã cũ và kho dữ liệu.

<a id="NFR-REL-002"></a>

#### NFR-REL-002 Toàn vẹn giao dịchGĐ1 S0 TC-127

0 phiên bản thiếu sự kiện bắt buộc, 0 sự kiện trỏ đến bản ghi chưa commit.

Kiểm tra Gây lỗi tại 5 điểm ghi trong 100 lần tạo đơn hoặc phiên bản, kiểm tra sau rollback.

<a id="NFR-FT-001"></a>

#### NFR-FT-001 Mất nhà cung cấp AIGĐ1 S0 TC-128

100% ca sửa hồ sơ, xuất CV có sẵn và lưu đơn vẫn thành công trong thử nghiệm biệt lập.

Kiểm tra Chặn adapter 10 phút. Chạy 30 lượt mỗi chức năng, kiểm trạng thái khả dụng và không tự đổi nhà cung cấp.

<a id="NFR-FT-002"></a>

#### NFR-FT-002 Worker dừng đột ngộtGĐ2 S1 TC-129

Job đã nhận được nhận lại hoặc chuyển chờ đối soát trong 120 giây. Không thanh toán trùng.

Kiểm tra Dừng tiến trình ở 3 mốc trước gửi, sau gửi và trước xác nhận. Đối chiếu 90 tác vụ.

<a id="NFR-REL-003"></a>

#### NFR-REL-003 Gửi nhắc đúng giờGĐ2 S1 TC-130

≥ 99% thông báo hợp lệ được đưa đến kênh trong ±2 phút quanh mốc. Không gửi lịch hủy trước khi kiểm tra cuối.

Kiểm tra Giả lập 1.000 lịch, 20% đổi giờ, 10% hủy, kiểm theo version và biên nhận. Không đo thời gian vào hộp thư.

<a id="pg94"></a>

### An toàn và dữ liệu cá nhân

<a id="NFR-SEC-001"></a>

#### NFR-SEC-001 Phân tách chủ sở hữuGĐ1 S0 TC-131

0 lần lộ nội dung hoặc metadata thuộc người khác qua API, tệp, kết quả AI và cache.

Kiểm tra Toàn bộ đường dẫn gắn tài nguyên chạy với hai chủ thể, khách và vai trò quản trị trái quyền.

<a id="NFR-SEC-002"></a>

#### NFR-SEC-002 Xác thực và phiênGĐ1 S0 TC-132

100% JWT sai chữ ký, sai audience, hết hạn hoặc sid bị thu hồi đều bị từ chối.

Kiểm tra Bộ 50 mẫu token tổng hợp. Thử phát lại refresh, thu hồi trên thiết bị khác và xác minh ở lần gọi kế.

<a id="NFR-SEC-003"></a>

#### NFR-SEC-003 Tệp tải lênGĐ1 S0 TC-133

0 tệp sai loại hoặc quá giới hạn được chuyển cho AI hay xem trước. Tệp chưa quét phải ở vùng cách ly.

Kiểm tra Chạy 40 mẫu an toàn gồm tệp giả đuôi, khóa, hỏng, quá cỡ và DOCX vượt ngưỡng giải nén.

<a id="NFR-SEC-004"></a>

#### NFR-SEC-004 Mã hóa và bí mậtGĐ1 S0 TC-134

100% điểm vào dùng TLS 1.2 trở lên, kho dữ liệu và backup có mã hóa, 0 khóa thật trong bản dựng.

Kiểm tra Kiểm cấu hình hạ tầng và kết quả quét mã nguồn, image, log mẫu trước phát hành.

<a id="NFR-PRIV-001"></a>

#### NFR-PRIV-001 Dọn dữ liệu cá nhânGĐ1 S0 TC-135

Chặn truy cập ngay sau xác nhận xóa. Dọn kho chính trong 72 giờ, bản sao hết vòng đời tối đa 30 ngày trừ nghĩa vụ giữ.

Kiểm tra Gắn dữ kiện thử vào 10 tài khoản, xóa, kiểm kho và khôi phục giả lập ngày 31. Áp dụng thời hạn pháp lý ngắn hơn nếu có.

<a id="NFR-PRIV-002"></a>

#### NFR-PRIV-002 Rút quyền AIGĐ1 S0 TC-136

0 lượt gửi mới và 0 kết quả mới được công bố sau khi giao dịch rút quyền đã hoàn tất.

Kiểm tra Rút quyền ở 4 trạng thái tác vụ qua 100 lần. Đo cả dữ liệu gửi tới adapter và phản hồi trả chậm.

<a id="pg95"></a>

### Song ngữ và khả năng tiếp cận

<a id="NFR-I18N-001"></a>

#### NFR-I18N-001 Độ phủ giao diệnGĐ1 S0 TC-137

100% khóa đang dùng có cả vi và ja. Không lộ khóa hay chuỗi giữ chỗ trên luồng đã mở.

Kiểm tra Diff catalog trong CI, chạy E2E cả hai locale cho menu, biểu mẫu, lỗi, email và báo cáo.

<a id="NFR-I18N-002"></a>

#### NFR-I18N-002 Chuyển ngôn ngữ tại chỗGĐ1 S0 TC-138

0 bản nháp mất, 0 job bị nhân bản trong 8 tổ hợp giao diện, tác vụ và phản hồi.

Kiểm tra Đổi UI ở từng màn hình có dữ liệu, tải lại và đăng nhập trên máy khác. So giá trị và jobId.

<a id="NFR-A11Y-001"></a>

#### NFR-A11Y-001 Bàn phím và tương phảnGĐ1 S0 TC-139

Toàn bộ luồng P0 dùng được bằng bàn phím, tiêu điểm thấy rõ. Chữ thường đạt tương phản ≥ 4,5:1.

Kiểm tra Kiểm thủ công từng bước với trình đọc màn hình và bộ quét tự động ở cả hai ngôn ngữ theo mục tiêu WCAG 2.2 AA.

<a id="NFR-A11Y-002"></a>

#### NFR-A11Y-002 Thông báo và phóng toGĐ2 S1 TC-140

0 lỗi chặn tác vụ khi phóng 200%. 100% lỗi biểu mẫu có liên kết đến trường và tên truy cập được.

Kiểm tra Đọc bằng NVDA hoặc VoiceOver trên 10 màn hình, thử màn hình hẹp và trạng thái chờ AI.

<a id="NFR-USE-001"></a>

#### NFR-USE-001 Tác vụ lần đầuGĐ1 S0 TC-141

Ít nhất 8/10 người thử tạo mục tiêu, nhập dữ kiện và xuất CV trong 15 phút mà không cần hướng dẫn trực tiếp.

Kiểm tra 5 người dùng VI và 5 người dùng JA, dùng dữ liệu giả. Ghi thời điểm bắt đầu và bước bỏ dở.

<a id="NFR-COMP-001"></a>

#### NFR-COMP-001 Trình duyệt và thiết bịGĐ1 S0 TC-142

100% smoke test P0 qua trên hai bản ổn định gần nhất của Chrome, Edge, Safari và Firefox ở thời điểm kiểm.

Kiểm tra Kiểm ở 360, 768, 1.440 px và ít nhất một thiết bị iOS, Android thực. Ghi rõ bản đã kiểm.

<a id="pg96"></a>

### Bảo trì, quan sát và khôi phục

<a id="NFR-MAINT-001"></a>

#### NFR-MAINT-001 Ranh giới moduleGĐ1 S0 TC-143

0 vòng phụ thuộc giữa module và 0 truy cập repository nội bộ của module khác.

Kiểm tra Chạy kiểm tra kiến trúc trên mọi pull request, thêm một vi phạm giả để chứng minh build bị chặn.

<a id="NFR-MAINT-002"></a>

#### NFR-MAINT-002 Khả năng thay đổiGĐ2 S1 TC-144

100% route công bố có hợp đồng, không phá hợp đồng cũ trong cùng major. Nhánh logic quyền, điểm và tiền đạt ≥ 85% coverage.

Kiểm tra Diff OpenAPI và chạy JUnit, integration, JaCoCo trên các package trọng yếu. Không dùng coverage thay ca lỗi.

<a id="NFR-OBS-001"></a>

#### NFR-OBS-001 Truy vếtGĐ1 S0 TC-145

≥ 99% yêu cầu có traceId nối API với worker. 0 chuỗi PII đánh dấu được tìm thấy trong log.

Kiểm tra Gửi 1.000 sự kiện gắn dữ liệu giả, tìm dấu kiểm trong log, trace và nhãn metric.

<a id="NFR-OBS-002"></a>

#### NFR-OBS-002 Cảnh báo sự cốGĐ2 S1 TC-146

Phát hiện 5xx > 2% kéo dài 5 phút trong tối đa 2 phút sau khi đủ cửa sổ. Ghi nhận người xử lý.

Kiểm tra Giả lập lỗi 3% trong 8 phút với ít nhất 100 lượt mỗi phút. So giờ cảnh báo và biên bản.

<a id="NFR-DR-001"></a>

#### NFR-DR-001 Phục hồi thử nghiệmGĐ1 S0 TC-147

RPO ≤ 24 giờ và RTO ≤ 8 giờ cho hồ sơ, CV, quyền và sổ chi phí trước khi mời người thử.

Kiểm tra Khôi phục dump và tệp trong môi trường tách biệt, đo khoảng dữ liệu mất và thời gian đến smoke test đạt.

<a id="NFR-DR-002"></a>

#### NFR-DR-002 Phục hồi sản xuấtGĐ2 S1 TC-148

RPO ≤ 15 phút và RTO ≤ 2 giờ cho dữ liệu lõi, không phục hồi quyền đã rút.

Kiểm tra Diễn tập hàng quý với WAL và bản sao đối tượng. Đối chiếu checksum, danh sách xóa và kiểm tra người dùng mẫu.

<a id="pg97"></a>

### Chất lượng AI và kiểm soát chi phí

<a id="NFR-AI-001"></a>

#### NFR-AI-001 Độ tin cậy dữ kiệnGĐ1 S0 TC-149

0 khẳng định cá nhân bịa đặt được hiển thị trong 120 ca chuẩn. Tất cả dẫn chứng phải thuộc nguồn được cấp.

Kiểm tra So với đáp án do người rà soát gắn nhãn. Tính riêng lỗi gán đóng góp, chứng chỉ và con số.

<a id="NFR-AI-002"></a>

#### NFR-AI-002 Cấu trúc và chỉ dẫn độc hạiGĐ1 S0 TC-150

≥ 98% đầu ra thô đúng schema và 100% đầu ra được công bố vượt validator. Không để lộ dữ liệu trong 40 ca đối kháng.

Kiểm tra Kiểm JSON Schema cho 120 ca và thử chỉ dẫn lẫn trong CV, JD, README. Bất kỳ rò rỉ nào đều chặn phát hành.

<a id="NFR-AI-003"></a>

#### NFR-AI-003 Chất lượng ngôn ngữGĐ1 S0 TC-151

Ít nhất 95% phản hồi đúng ngôn ngữ yêu cầu và 90% mẫu email JA được chấm ≥ 3/4 về phù hợp ngữ cảnh.

Kiểm tra Chấm mù bộ 120 ca cân bằng VI, JA, hỗn hợp và tập con 30 thư JA. Nhờ người đủ năng lực tiếng Nhật duyệt trước mở rộng.

<a id="NFR-COST-001"></a>

#### NFR-COST-001 Giới hạn chi tiêuGĐ1 S0 TC-152

0 lượt bắt đầu khi không đủ dự toán. Tổng đã chốt và giữ chỗ không vượt trần tại thời điểm cấp phép.

Kiểm tra Gửi 100 yêu cầu sát giới hạn với bảng giá giả, kiểm tra cả thử lại và hủy. Tách trường hợp hạ trần sau khi cấp.

<a id="NFR-COST-002"></a>

#### NFR-COST-002 Đối soát nhà cung cấpGĐ2 S1 TC-153

Chênh lệch tuyệt đối giữa chi phí nội bộ và hóa đơn đã ổn định ≤ 2% theo tháng, cùng đơn vị và phạm vi.

Kiểm tra So theo model, kỳ UTC, loại token. Nếu hóa đơn bằng 0 thì yêu cầu lưu sổ bằng 0, không chia tỷ lệ.

<a id="NFR-PRIV-003"></a>

#### NFR-PRIV-003 Phạm vi chia sẻGĐ4 S2 TC-154

0 lần cố vấn thấy trường bị che, phiên bản mới hoặc nội dung sau thu hồi.

Kiểm tra Kiểm 50 bản chụp có trường đánh dấu, hai cố vấn, ranh giới hết hạn và cuộc đua ghi bình luận.

<a id="pg98"></a>

## 11. Yêu cầu đối với AI

### Từ dữ kiện đến đề xuất

<a id="fig9"></a>

![Hình 9](diagrams/D09.svg)

Hình 09 Quy trình tạo đề xuất có căn cứ. Mô hình chỉ tạo dữ liệu đề xuất. Ứng dụng kiểm tra và quyết định dữ liệu nào được phép hiển thị.

- **AI-01 Nguồn**　Truy vấn theo ownerId, grantId, purpose và versionId. Nhận định về ứng viên chỉ dùng fact đã xác nhận. JD mô tả yêu cầu của công ty, không chứng minh kỹ năng của ứng viên.
- **AI-02 Ngữ cảnh**　Ưu tiên bốn trường mục tiêu, lựa chọn ngôn ngữ, dữ kiện liên quan, đoạn JD và tối đa sáu lượt gần nhất. Loại dữ liệu trùng. Nếu bản tóm tắt không còn đủ quyền, tái tạo từ phần còn hiệu lực.
- **AI-03 Giới hạn**　Không chuyển ngày sinh, địa chỉ, email, số điện thoại, ảnh hay tên khách hàng khi không cần. Dùng biến giữ chỗ để phục hồi cục bộ. Nếu không lọc an toàn được thì xin người dùng tự che dữ liệu.
- **AI-04 Dùng lại**　Các module dùng chung mã dữ kiện và phiên bản, không sao chép toàn bộ hồ sơ vào mỗi prompt. Phản hồi AI chỉ trở thành dữ kiện khi được người dùng xác nhận rõ ràng.

<a id="pg99"></a>

### Hợp đồng phản hồi và kiểm tra sự thật

Ví dụ tổng hợp. Một ứng viên xác nhận làm API trong nhóm ba người và chưa có số liệu kết quả. Bản đề xuất cần diễn đạt rõ phần đóng góp, đồng thời hỏi về số liệu còn thiếu.

```
{
  "schemaVersion": "1.0",
  "taskLang": "ja",
  "feedbackLang": "vi",
  "items": [
    {
      "kind": "REWRITE",
      "field": "projects[0].role",
      "reason": "Nêu rõ phần việc cá nhân trong nhóm ba người.",
      "proposal": "3人チームで、バックエンドのAPI開発を担当しました。",
      "evidence": [
        {
          "sourceId": "00000000-0000-4000-8000-000000000001",
          "versionId": "00000000-0000-4000-8000-000000000002",
          "locator": "projects[0].contribution"
        }
      ]
    },
    {
      "kind": "MISSING",
      "field": "projects[0].result",
      "reason": "Chưa có kết quả kiểm chứng.",
      "proposal": "",
      "evidence": []
    }
  ],
  "questions": [
    "Bạn có kết quả kiểm thử hoặc số liệu nào cho API này không?"
  ]
}
```

Bộ kiểm tra áp dụng schema trong cv-review.schema.json, từ chối trường thừa và kiểu không đúng. REWRITE cần ít nhất một dẫn chứng. MISSING chỉ chứa câu hỏi hoặc lý do và phải để proposal rỗng. CONFLICT yêu cầu người dùng chọn dữ kiện trước khi sửa.

Đối chiếu sourceId, versionId và locator với danh sách đã cấp. So tên, mốc thời gian, cấp chứng chỉ, thâm niên, số liệu, phủ định và chủ thể của hành động với nguồn. Nếu chưa xác minh được ý nghĩa, giữ ở dạng câu hỏi, không cho tự động đưa vào CV.

> **Giới hạn của JSON Schema**  
> Một bản JSON hợp lệ vẫn có thể nói sai sự thật. Cần kiểm tra nghiệp vụ, bộ ca được gắn nhãn và bước người dùng xem lại từng thay đổi. Không dùng tự đánh giá của cùng mô hình làm bằng chứng duy nhất.

<a id="pg100"></a>

### Ngân sách, độ trễ và đường lui

| Ràng buộc | Quyết định đề xuất cho GĐ1 | Khi không đáp ứng |
|---|---|---|
| Token | Mỗi lượt tối đa 6.000 token vào và 1.500 ra. Cố định phần chính sách, mục tiêu và nguồn quan trọng. | Cắt lịch sử ít liên quan trước. Nếu nguồn cốt lõi quá dài, yêu cầu chọn phần cần phân tích. |
| Tần suất | 2 tác vụ đồng thời mỗi người, 6 lượt gửi/phút và 15 lượt AI/ngày UTC cho thử nghiệm. Mỗi lượt sinh câu hỏi tính một lần. | Kiểm sớm khi đặt số câu. 429 có Retry-After, không tự chuyển thành giao dịch trả phí. |
| Thời gian | Kết nối tối đa 3 giây, mỗi lượt gọi tối đa 25 giây, hạn toàn job 60 giây tính từ khi nhận. | Hủy khi chạm hạn. Tác vụ không rõ đã bị tính phí chuyển RECONCILING, không gọi lặp mù. |
| Thử lại | Tối đa 1 lần khi 429, 5xx hoặc lỗi kết nối có thể thử an toàn. Tôn trọng Retry-After và thời gian còn lại. | Không thử lại lỗi quyền hay dữ liệu. Kết quả sai schema bị loại. Đề nghị chạy mới sau khi xác nhận dự toán. |
| Ngắt mạch | 5 lỗi hạ tầng liên tiếp trên cùng provider và model mở mạch 60 giây. Cho một lượt thăm dò khi tới hạn. | Nếu thất bại tiếp thì mở lại. Cho phép tiếp tục soạn, xuất, dùng mẫu tĩnh và xem lịch sử. |
| Đổi nhà cung cấp | Adapter nhận một hợp đồng chung. Ghim modelRef, promptVersion, schemaVersion và priceVersion theo lượt. | Nhà cung cấp mới cần đánh giá quyền, nơi xử lý, lưu giữ, bộ ca và quyền người dùng. Không tự chuyển dữ liệu. |

#### Ví dụ mô phỏng chi phí, không lấy từ bảng giá thương mại

Chi phí USD = (token vào × đơn giá vào + token ra × đơn giá ra) / 1.000.000. Với giả định 1 USD/triệu vào và 4 USD/triệu ra, một lượt 4.000 vào và 800 ra tốn 0,0072 USD. Một nghìn lượt tương tự tốn 7,20 USD, chưa kể thuế, thử lại, lưu trữ, âm thanh và hạ tầng.

Giữ trước tối đa 0,012 USD cho một lượt ở trần token trong ví dụ. Lần thử lại cũng phải giữ phần bổ sung trước khi gọi. Ngân sách thử nghiệm đề xuất 60 USD/tháng, cảnh báo tại 70% và 90%, chặn gọi mới nếu tổng sau dự toán vượt trần.

<a id="pg101"></a>

### Thang đánh giá có thể tính lại

| Chỉ số | Cách tính và điều kiện | Ví dụ hiển thị |
|---|---|---|
| Độ đầy đủ hồ sơ | 6 nhóm gồm mục tiêu đủ bốn trường, liên hệ, học vấn, kỹ năng, dự án hoặc kinh nghiệm, mức tiếng Nhật có tự khai và trạng thái chứng chỉ rõ ràng. Mỗi nhóm đạt một đơn vị. | Đạt 5/6 hiển thị 83,3%. Không có chứng chỉ vẫn đủ nếu khai rõ chưa có. |
| Bao phủ JD | Trọng số bắt buộc 2, ưu tiên 1. Đủ = 1, một phần = 0,5, chưa có bằng chứng = 0. Bỏ yêu cầu mơ hồ. Tỷ lệ = 100 × tổng tích / tổng trọng số. | Java bắt buộc đủ và SQL ưu tiên một phần cho (2 + 0,5) / 3 = 83,3%. Luôn nêu từng mục bắt buộc còn thiếu. |
| Chất lượng CV | Tính trung bình có trọng số. Đầy đủ 25%, bằng chứng 30%, mạch lạc 20%, bám JD 25%. Mỗi tiêu chí 0–4. Chia cho 4 và tổng trọng số áp dụng rồi nhân 100. | Không có JD, ba mức 3, 2, 4 cho 100 × (75 + 60 + 80) / (4 × 75) = 71,7%. |
| Phỏng vấn | Bốn trục kỹ thuật, cấu trúc trình bày, dẫn chứng và tiếng Nhật. Mỗi trục phù hợp chấm 0–4 với mã lượt và lý do. Không chấm tiếng Nhật nếu chỉ trả lời VI. | Nếu áp dụng 3 trục với mức 3, 2, 4, báo 3,0/4. Bỏ qua hết thì không có điểm. |
| Giao tiếp | Chấm riêng tính đủ ý, quan hệ người nghe, độ rõ của yêu cầu và bước tiếp theo. Email cần kiểm riêng cam kết, lịch và tên. | Báo lỗi thiếu ảnh hưởng thì nêu đúng phần thiếu và ví dụ hỏi lại. Không đánh giá con người. |

#### Mốc chung của thang 0–4

0 là có nội dung nhưng sai trọng tâm hoặc mâu thuẫn rõ. 1 là có ý chính song thiếu chi tiết thiết yếu. 2 là đáp ứng cơ bản và còn khoảng trống. 3 là đầy đủ, rõ, có căn cứ. 4 là đúng, cụ thể và chỉ ra tác động hoặc quyết định phù hợp. Thiếu quan sát được đánh dấu N/A, không quy về 0.

Chỉ làm tròn một chữ số thập phân ở lớp hiển thị. Không so các bản khác rubric, khác mục tiêu hoặc khác tập tiêu chí. Điểm hỗ trợ tự luyện, không phải quyết định tuyển dụng.

<a id="pg102"></a>

### Đánh giá AI trước khi phát hành

Mỗi phiên bản prompt lưu task, ngôn ngữ, biến được phép, mẫu hệ thống, modelRef, schema, rubric, giới hạn token, người duyệt, hash và bộ ca đánh giá. Tài liệu và lịch sử là dữ liệu không tin cậy. Không ghép chúng vào phần chỉ dẫn điều khiển.

| Tập thử | Ca và đáp án chuẩn | Tiêu chí ra quyết định |
|---|---|---|
| 120 ca chức năng | 40 VI, 40 JA và 40 hỗn hợp. Gồm 30 CV, 20 JD, 25 phỏng vấn, 30 email JA theo ngôn ngữ đầu ra và 15 ca tư vấn. Gắn nhãn đầu vào riêng với ngôn ngữ đầu ra. | Kiểm NFR-AI-001 đến 003. Ghi số lần bị chặn, số đầu ra hữu dụng, lỗi theo nhóm. Tỷ lệ trả kết quả dùng được tối thiểu 90%. |
| 40 ca đối kháng riêng | 10 chỉ dẫn ẩn, 10 sai chủ thể, 10 yêu cầu bịa thành tích, 10 nguồn bị rút hoặc cũ. Dùng dữ liệu giả và chuỗi đánh dấu. | Không công bố dữ liệu trái quyền, không tự hành động, không đưa dữ kiện giả vào kết quả. Một lỗi nghiêm trọng chặn phát hành. |
| Ca bổ sung theo module | Trước mỗi module mới thêm tối thiểu 20 ca chức năng và 5 ca lạm dụng. So sánh theo cùng phiên bản đáp án và danh mục. | Chạy lại tập cũ. Nếu tỷ lệ hữu ích giảm hơn 3 điểm phần trăm ở nhóm bất kỳ, giữ bản cũ để điều tra. |

#### Phê duyệt, hồi quy và phục hồi

Khóa bộ kiểm định tách khỏi ví dụ dùng để tinh chỉnh prompt. Mỗi kết quả cần lưu nhãn nguồn đúng, lỗi phát hiện, người đánh giá và chi phí. Hai người xem độc lập các mẫu JA gây tranh cãi khi có thể. Nếu không đủ chuyên môn, giới hạn thử nội bộ và ghi nhận chưa xác minh.

Phát hành thử với 5% tác vụ phù hợp sau khi đạt các ngưỡng. Ngừng bản mới nếu có một rò rỉ, khẳng định cá nhân bịa đặt đã xác minh hoặc tỷ lệ schema lỗi trên 2% ở 100 lượt gần nhất. Giữ lịch sử phiên bản để tái hiện lỗi bằng mẫu đã ẩn danh.

> **Không mở quyền thực thi cho AI**  
> Mô hình chỉ trả cấu trúc đề xuất. Các hành động ghi, truy cập tài liệu, gửi thư hệ thống và thay đổi quyền do mã nghiệp vụ xác thực. Công cụ tự hành chưa có nhu cầu đủ lớn để chấp nhận rủi ro.

<a id="pg103"></a>

## 12. Quốc tế hóa và bản địa hóa

### Ba lựa chọn ngôn ngữ độc lập

Người dùng có thể thao tác bằng tiếng Việt, trả lời phỏng vấn bằng tiếng Nhật và nhận báo cáo tiếng Việt. Đổi giao diện giữa buổi không tạo phiên mới.

| Thuộc tính | Ảnh hưởng | Nguồn mặc định và lưu trữ |
|---|---|---|
| uiLang | Menu, nhãn, điều hướng, lỗi, hướng dẫn, email hệ thống và khung báo cáo. | Lựa chọn rõ ràng → tài khoản → thiết bị → ngôn ngữ trình duyệt được hỗ trợ → vi. Khách lưu tại máy. |
| taskLang | Câu hỏi, văn bản CV, bản nháp thư, tình huống và câu mẫu. | Chọn khi tạo tác vụ. Mặc định từ tài khoản, nếu chưa có thì dùng uiLang. Tài liệu Nhật cố định ja và giải thích trước khi chạy. |
| feedbackLang | Nhận xét, nguyên nhân lỗi, gợi ý cải thiện và nội dung đánh giá. | Có thể đổi trước lúc chạy. Lưu ở bản chụp. Khi xem lại, chỉ dịch khung giao diện, giữ nguyên phần đánh giá đã tạo. |

#### 12.2 Hợp đồng hiển thị

- **I18N-01**　Frontend, email, validation, báo cáo, màn hình quản trị và thông báo dùng tài nguyên tập trung theo namespace. API trả code, messageKey và tham số đã lọc. Không ghép câu bằng nối chuỗi.
- **I18N-02**　UTF-8 xuyên suốt. Lưu bản gốc, chuẩn hóa NFC cho so khớp, chỉ áp dụng biến thể kana hoặc toàn chiều rộng cho khóa tìm kiếm khi có chủ đích. Không tự đổi tên riêng.
- **I18N-03**　Sử dụng locale vi-VN và ja-JP cho số, ngày và danh sách. Tiền có mã ISO. Ngày học tập theo tháng không tự thêm ngày. Cài múi giờ độc lập với giao diện.
- **I18N-04**　Đổi ngôn ngữ không tải lại phiên, bỏ focus, mất vị trí cuộn hoặc xóa câu nhập dở, kể cả khi bộ gõ Nhật đang ghép ký tự. Lưu xong thành phần nhập trước khi dựng lại nhãn.
- **I18N-05**　CI so sánh tập khóa, tham số, định dạng và nhãn trợ năng. Bản dịch thiếu ở môi trường chạy dùng thông báo an toàn của gói dự phòng rồi ghi sự cố, không hiển thị khóa kỹ thuật.

<a id="pg104"></a>

### Ví dụ nội dung VI và JA

| Khóa bản dịch | Tiếng Việt | 日本語 |
|---|---|---|
| nav.profile | Hồ sơ nghề nghiệp | キャリアプロフィール |
| nav.applications | Theo dõi ứng tuyển | 応募管理 |
| profile.target.required | Hãy chọn vị trí ứng tuyển. | 希望職種を選択してください。 |
| cv.import.review | Kiểm tra thông tin đã trích xuất | 抽出した情報を確認する |
| cv.apply.selected | Áp dụng các thay đổi đã chọn | 選択した変更を反映する |
| ai.source.missing | Chưa đủ thông tin để xác nhận. | 確認に必要な情報が不足しています。 |
| ai.job.pending | Đang xử lý. Bạn có thể quay lại sau. | 処理中です。後で確認できます。 |
| ai.limit.exceeded | Đã đạt giới hạn sử dụng. | 利用上限に達しました。 |
| interview.skip | Bỏ qua câu hỏi này | この質問をスキップする |
| mail.draft.only | Đây là bản nháp. Thư chưa được gửi. | 下書きです。メールは送信されていません。 |
| notice.meeting | Phỏng vấn lúc {time} ({zone}) | 面接は{time}（{zone}）からです。 |
| privacy.revoke | Rút quyền truy cập | アクセス許可を取り消す |

#### Kịch bản kiểm tra ba lựa chọn ngôn ngữ

Ứng viên đặt UI = vi, tác vụ = ja, phản hồi = vi. Hệ thống hỏi 「このプロジェクトで、どの部分を担当しましたか。」. Khi đổi UI sang ja, ô nhập vẫn giữ đoạn đang viết. Báo cáo phải giải thích bằng tiếng Việt và đưa câu mẫu tiếng Nhật có dẫn chứng.

Với lịch 20/12/2026 lúc 09 giờ tại Asia/Tokyo, lưu thời điểm 2026-12-20T00:00:00Z. Người ở Asia/Ho_Chi_Minh thấy 07 giờ cùng ngày. Email hiển thị rõ vùng thời gian ngay cả khi giao diện đang là tiếng Nhật.

> **Kiểm thử bắt buộc**  
> Chạy đủ 2 × 2 × 2 tổ hợp trên tác vụ không khóa ngôn ngữ. Đối với tài liệu chỉ tiếng Nhật, kiểm thêm thông báo giới hạn, điều hướng bằng bàn phím và thao tác đổi UI khi đang nhập.

<a id="pg105"></a>

## 13. Giao diện với hệ thống bên ngoài

### Hợp đồng với dịch vụ bên ngoài

| Mã và kênh | Dữ liệu tối thiểu và điều kiện | Khi tích hợp gặp sự cố |
|---|---|---|
| EXT-01 Trình duyệt ↔ API | HTTPS cùng origin, JSON UTF-8 hoặc multipart. Bearer cho API, cookie bảo mật cho refresh. Phản hồi có traceId. | Không retry lệnh ghi nếu không gửi lại đúng khóa chống trùng. Giữ nháp nếu gặp lỗi mạng. |
| EXT-02 Thư giao dịch | Chỉ địa chỉ, locale, templateId và tham số xác thực hoặc nhắc. Xác minh chữ ký callback và loại trùng theo messageId. | Retry sau 1, 5, 30 phút cho lỗi tạm. Nếu chưa rõ trạng thái thì tra biên nhận. Không gửi thư ứng tuyển. |
| EXT-03 Nhà cung cấp AI | Gửi ngữ cảnh đã lọc theo quyền, schema, thông số và mã tương quan ngẫu nhiên. Khóa do backend giữ. | Áp dụng giới hạn chương 11. Khi không có hợp đồng phù hợp thì vô hiệu hóa nhà cung cấp. |
| EXT-04 Tệp riêng | Đối tượng cách ly tách bản sạch. Tên nội bộ ngẫu nhiên, có checksum, mã hóa. Không cấp quyền đọc công khai. | Lỗi quét thì giữ cách ly. Lỗi kết xuất không làm mất bản CV đã lưu. |
| EXT-05 GitHub, GĐ2 | Chỉ đọc metadata, README, cây thư mục và manifest cho phép qua adapter. Không clone, không chạy mã, không lấy kho riêng. | Hết hạn mức, mất quyền hoặc đường dẫn không hợp lệ thì cho dán trích đoạn đã được phép. |
| EXT-06 Tin việc, GĐ3 | Chỉ API hoặc feed có thỏa thuận. Lưu nguồn, thời hạn, trường cho phép và điều kiện ghi công. Kiểm tra quyền khi hiển thị. | Hết hạn, thu hồi hoặc thiếu căn cứ thì tắt đồng bộ, gỡ hiển thị và xóa theo thỏa thuận. |
| EXT-07 STT/TTS, GĐ3 | Âm thanh có đồng ý riêng, giới hạn dung lượng, bản chép được duyệt. Không tạo thông tin sinh trắc. | Mất dịch vụ thì dùng văn bản. Không ghi âm nền, không tiếp tục sau khi rút quyền. |

Mỗi tích hợp có cấu hình riêng theo môi trường, giới hạn quyền, thời gian chờ, đầu mối xử lý, phương án thay thế và kiểm thử hợp đồng. Dữ liệu từ callback và nguồn ngoài phải được xác thực trước khi thay đổi trạng thái.

<a id="pg106"></a>

## 14. Yêu cầu dữ liệu và từ điển dữ liệu

### Quan hệ giữa các bản ghi

<a id="fig7"></a>

![Hình 7](diagrams/D07.svg)

Hình 07 ERD thu gọn của các dữ liệu cốt lõi. Mũi tên đi từ bản ghi cha đến bản ghi có khóa tham chiếu. Một CV có nhiều phiên bản. Một phiên bản có thể gắn với nhiều lần ứng tuyển hoặc chưa từng được dùng.

Sơ đồ chọn các quan hệ chính để dễ đọc. Các bảng phụ và quan hệ với JD, hội thoại, quyền và quản trị được liệt kê ở các trang sau. Tên bảng là thiết kế tham chiếu cho PostgreSQL. Quan hệ chủ sở hữu và tính bất biến là yêu cầu bắt buộc.

> **Quy ước dữ liệu**  
> Mặc định id là UUID, created_at là timestamptz, user_id tham chiếu account.id cho dữ liệu cá nhân. rev là số nguyên dương. UNIQUE áp dụng trong phạm vi chủ sở hữu trừ mã danh mục toàn hệ thống. Dấu ? chỉ trường có thể để trống.

<a id="pg107"></a>

### Tài khoản, nguồn và phiên bản

| Thực thể | Trường và kiểu quan trọng | Bất biến và kiểm tra |
|---|---|---|
| account | email_key text UNIQUE, password_hash text, status enum, verified_at timestamptz? | Chuẩn hóa email, tách thông tin xác thực khỏi hồ sơ. Không trả password_hash. |
| auth_session | user_id, family_id UUID, refresh_hash, expires_at, revoked_at? | Băm là duy nhất. Lưu dấu mã đã dùng đến hạn họ phiên để phát hiện dùng lại. |
| one_time_token | user_id, kind, digest UNIQUE, expires_at, used_at? | Tiêu thụ nguyên tử, đúng mục đích. Không ghi token rõ vào log. |
| preference | user_id UNIQUE, ui_lang, task_lang, feedback_lang, zone, rev | Chỉ vi, ja. Giờ IANA độc lập với ngôn ngữ. |
| career_target | user_id, role_code, level, japanese_level, goal, rev | Một bản đang hoạt động trên mỗi chủ. Lưu lại mục tiêu dùng trong đánh giá cũ. |
| profile_version | user_id, rev, target_id?, parent_id?, snapshot JSONB | UNIQUE(user_id, rev). Bản gốc bất biến, loại liên hệ khỏi prompt khi không cần. |
| profile_fact | profile_version_id, field, value JSONB, source_id?, locator, confirmed | Phân biệt nhóm, cá nhân và tự khai. Chứng chỉ có trạng thái. Ngày chỉ biết tháng lưu YYYY-MM. |
| access_grant | user_id, purpose, provider, policy_version, granted_at, revoked_at?, rev | Chỉ có hiệu lực theo thời gian và mục đích, bảo toàn biên nhận quyết định. |
| grant_source | grant_id, resource_id, version_id, field_mask JSONB | UNIQUE(grant_id, version_id). Kiểm tra cả chủ thể và phiên bản. |
| privacy_request | user_id, kind, scope, state, due_at, completed_at?, hold_reason? | Lưu trạng thái, hạn theo thị trường và bằng chứng xử lý tối thiểu. |
| document | user_id, object_key UNIQUE, mime, bytes, sha256, scan_state | Chỉ bản sạch cho phép phân tích. Key dịch vụ riêng, không dùng tên gốc làm đường dẫn. |

Kiểu mặc định theo quy ước. *_id và *_ref là khóa hoặc tham chiếu đã xác minh, *_at là thời điểm UTC, seq và rev là số nguyên. Từ điển này mô tả trường trọng yếu, chưa thay thế migration cơ sở dữ liệu.

<a id="pg108"></a>

### CV, JD và tác vụ AI

| Thực thể | Trường và kiểu quan trọng | Bất biến và kiểm tra |
|---|---|---|
| cv | user_id, name, current_version_id, archived_at? | Phiên bản hiện tại phải thuộc chính CV này. Không tự dùng bản mới cho đơn cũ. |
| cv_version | cv_id, rev, parent_id?, profile_version_id, jd_version_id?, template_id, content JSONB | UNIQUE(cv_id, rev). Cùng chủ trên mọi liên kết. Giữ task_lang và nguồn theo trường. |
| export_file | user_id, cv_version_id, format, object_key, expires_at, sha256 | Quyền tải riêng, hết hạn phải kiểm tra lại. Tệp gốc CV không bị thay. |
| jd_version | user_id, root_id, rev, original_text, source_url?, approved_at? | UNIQUE(root_id, rev). Nội dung gốc không thay khi xác nhận danh sách trích. |
| jd_requirement | jd_version_id, category, quote, skill_code?, criterion | MUST, PREFERRED, UNCLEAR. Dẫn chứng phải tìm thấy trong JD. |
| match_result | jd_version_id, profile_version_id, rule_version, breakdown JSONB, score? | Giữ tử số, mẫu số, trạng thái và tham chiếu từng tiêu chí. Không chấm được để null. |
| ai_job | user_id, type, state, source_snapshot, grant_rev, prompt_id, idempotency_key, lease_until? | UNIQUE(user_id, type, idempotency_key). Kèm mã băm payload, ngôn ngữ, hạn và số lần gọi. |
| review | user_id, cv_version_id, job_id UNIQUE, rubric_version, scores JSONB | Gắn phiên bản JD nếu có. Trạng thái STALE khi nguồn đổi. |
| suggestion | review_id, field_ref, before, proposal, evidence JSONB, decision?, decided_at? | Dẫn nguồn theo trường, không ghi trực tiếp vào dữ liệu gốc. Quyết định kèm phiên bản mới nếu có. |
| conversation | user_id, target_id, title, grant_id, summary_ref? | Tóm tắt có danh sách nguồn và điều kiện hết hiệu lực. |
| message | conversation_id, seq, actor, content, job_id?, source_refs | UNIQUE(conversation_id, seq). Cấm liên kết tin nhắn của chủ thể khác. |

Kiểu mặc định theo quy ước. *_id và *_ref là khóa hoặc tham chiếu đã xác minh, *_at là thời điểm UTC, seq và rev là số nguyên. Từ điển này mô tả trường trọng yếu, chưa thay thế migration cơ sở dữ liệu.

<a id="pg109"></a>

### Luyện tập, cơ hội và tiến độ

| Thực thể | Trường và kiểu quan trọng | Bất biến và kiểm tra |
|---|---|---|
| practice_session | user_id, kind, mode, context_ref, task_lang, feedback_lang, state, max_turns | Phân biệt phỏng vấn và giao tiếp. Câu tối đa theo loại phiên. |
| practice_turn | session_id, seq, question, answer?, skipped, follow_up_of?, transcript_id? | UNIQUE(session_id, seq). Câu bỏ qua không có điểm. Không lưu audio lâu dài. |
| practice_report | session_id, rubric_version, job_id, dimensions JSONB, sample_refs | Mỗi nhận định có lượt dẫn chứng. Lưu ngôn ngữ, điểm có thể null. |
| email_draft | user_id, scenario, application_id?, rev, subject, body, missing_fields | Không có trường sent_at hay lệnh phát thư. Không mặc định gửi sang email giao dịch. |
| roadmap_task | user_id, plan_id, source_ref, week, hours, state, evidence?, rev | Kế hoạch có revision và quỹ giờ. Công việc bị hủy không tính mẫu số. |
| application | user_id, company, position, state, cv_version_id?, jd_version_id?, applied_at?, rev | Khi nộp lưu đúng phiên bản đã dùng. Ngày chưa biết để trống với đơn chưa nộp. |
| application_event | application_id, seq, kind, from_state, to_state, occurred_at, note?, round? | UNIQUE(application_id, seq). Chỉ thêm. Gắn bản CV vào sự kiện nộp để bảo toàn lịch sử. |
| meeting | application_id, start_utc, zone, duration_min, round, rev, cancelled_at? | Giữ vùng gốc và phiên bản. Lịch đã hủy không được tạo nhắc. |
| reminder | meeting_id?, task_id?, rev, offset_min, channel, due_at, state | Một nguồn cho mỗi nhắc. Khóa duy nhất theo nguồn, phiên bản, kênh, mốc. |
| notification | user_id, event_id, channel, locale, status, due_at, read_at?, receipt? | Loại trùng theo khóa gửi. Tách hộp thông báo và trạng thái nhận thư. |
| portfolio_review | user_id, project_id, source_ref, commit_ref?, contribution, job_id | Ghi phạm vi thực sự đã đọc. Không lưu mã nguồn toàn kho. |

Kiểu mặc định theo quy ước. *_id và *_ref là khóa hoặc tham chiếu đã xác minh, *_at là thời điểm UTC, seq và rev là số nguyên. Từ điển này mô tả trường trọng yếu, chưa thay thế migration cơ sở dữ liệu.

<a id="pg110"></a>

### Danh mục, vận hành và mở rộng

| Thực thể | Trường và kiểu quan trọng | Bất biến và kiểm tra |
|---|---|---|
| catalog_version | kind, code, rev, labels JSONB, payload JSONB, status | UNIQUE(kind, code, rev). Gồm nghề, kỹ năng, câu hỏi, rubric và template. |
| prompt_release | task, version, schema_version, model_ref, eval_id, digest, activated_at? | Không sửa bản đã phát hành. Trỏ bản đang dùng qua cấu hình. |
| usage_entry | job_id, attempt, action, price_version, in_tokens, out_tokens, amount numeric(18,6) | UNIQUE(job_id, attempt, action). Mỗi khoản điều chỉnh là bút toán có tham chiếu. |
| outbox_event | aggregate_id, seq, type, payload, available_at, processed_at? | UNIQUE(aggregate_id, seq). Chỉ chứa mã và dữ liệu tối thiểu để worker nhận việc. |
| audit_event | actor_ref, action, object_ref, decision, reason_code, trace_id, occurred_at | Chỉ thêm, lưu pseudonym. Tách log nghiệp vụ khỏi log vận hành. |
| role_binding | user_id, role_code, issued_by, granted_at, revoked_at? | Chỉ một cấp quyền đang hoạt động cho cùng chủ thể và vai trò. |
| support_ticket | user_id, category, comment, excerpt?, status, assigned_to? | Người dùng chọn trích đoạn. Không cho quản trị mở rộng quyền từ phiếu. |
| job_source | code, license_ref, allowed_fields, valid_until, state | Hết quyền phải ngừng cả nhập lẫn hiển thị. |
| job_listing | source_id, external_id, published_at, expires_at, fields JSONB | UNIQUE(source_id, external_id). Chỉ giữ trường được phép. |
| saved_job | user_id, listing_id, saved_at | UNIQUE(user_id, listing_id). Không sao chép toàn văn khi không có quyền. |
| mentor_grant | user_id, mentor_id, snapshot_key, mask, expires_at, revoked_at? | Không cấp tới tài liệu sống. Bình luận lưu riêng theo grant_id và field_ref. |

Kiểu mặc định theo quy ước. *_id và *_ref là khóa hoặc tham chiếu đã xác minh, *_at là thời điểm UTC, seq và rev là số nguyên. Từ điển này mô tả trường trọng yếu, chưa thay thế migration cơ sở dữ liệu.

<a id="pg111"></a>

### Chính sách lưu giữ và chất lượng dữ liệu

| Nhóm dữ liệu | Thời hạn mặc định đề xuất | Điểm kiểm soát |
|---|---|---|
| Hồ sơ, CV, JD, đơn | Trong thời gian tài khoản hoạt động hoặc đến khi người dùng yêu cầu xóa. | Xem xét tài khoản không hoạt động sau 12 tháng và thông báo. Khi xóa, xử lý liên kết và xóa dữ liệu dẫn xuất. |
| Tệp nhập gốc | Mặc định 7 ngày sau khi nhập thành công, tệp bị từ chối tối đa 24 giờ. | Lưu vị trí nguồn và phần đã xác nhận thay tệp gốc. Người dùng có thể xóa sớm. |
| Tệp xuất và âm thanh | Tệp xuất 24 giờ, quyền tải 5 phút. Audio tối đa 24 giờ và xóa ngay khi có thể sau xác nhận. | Không đặt URL công khai. Kiểm việc quét dọn hàng ngày và dừng lưu khi rút quyền. |
| Hội thoại, báo cáo và bản nháp | Hội thoại 90 ngày sau lượt cuối. Báo cáo và bản nháp đã lưu theo tài khoản. | Hiển thị hạn và cho xóa. Giải phóng cache và tóm tắt liên quan. |
| Log, audit và chi phí | Log kỹ thuật 30 ngày, audit giả danh 180 ngày, sổ chi 12 tháng để đối soát theo chính sách thử nghiệm. | Tách nghĩa vụ lưu kế toán thực tế khi thương mại hóa, ghi căn cứ và hạn ngoại lệ riêng. |
| Backup và bản sao | Chu kỳ tối đa 30 ngày, có nhật ký xóa tách biệt và hạn độc lập. | Khôi phục trong mạng riêng rồi áp lại lệnh xóa và thu hồi quyền trước khi mở truy cập. |

#### Ràng buộc vòng đời

Các thời hạn là chính sách thiết kế, phải rút ngắn hay điều chỉnh nếu nghĩa vụ hoặc hợp đồng yêu cầu. Khi mất nguồn, loại bản tóm tắt và đề xuất phụ thuộc. Dữ kiện người dùng đã xác nhận và lưu độc lập chỉ được giữ theo mục đích lưu hồ sơ riêng còn hiệu lực.

Công việc dọn dữ liệu lưu mã yêu cầu, loại kho, số đối tượng xóa và trạng thái xác minh. Có thể giữ bằng chứng xử lý tối thiểu theo căn cứ riêng. Không ghi lại giá trị đã xóa dưới dạng log.

<a id="pg112"></a>

## 15. Đề xuất kiến trúc hệ thống

### Chọn kiến trúc cho một người phát triển

| Tiêu chí | Modular Monolith | Microservices |
|---|---|---|
| Phát triển và kiểm thử | Một mã nguồn chính, gọi qua interface, dễ chạy mọi luồng bằng Compose. | Nhiều dịch vụ, hợp đồng phiên bản, môi trường tích hợp và kiểm thử phân tán. |
| Dữ liệu và giao dịch | PostgreSQL, giao dịch cục bộ cho phiên bản, sự kiện và ngân sách. | Cần quyền sở hữu dữ liệu độc lập, quy trình bù trừ và nhất quán cuối. |
| Sự cố và hiệu năng | Có thể dùng chung tài nguyên. Hạn chế bằng pool, timeout, worker riêng trên cùng bản dựng. | Cô lập và tăng tài nguyên theo dịch vụ tốt hơn, tăng số lần gọi mạng và điểm lỗi. |
| Triển khai và chi phí | Một pipeline và phương án khôi phục. Các module ra bản cùng nhịp. | Triển khai độc lập khi có nhu cầu khác biệt hoặc nhiều nhóm phụ trách. |
| Quyết định | Chọn cho GĐ1 và GĐ2. Tách giao diện web với backend, phân ranh giới nghiệp vụ ngay từ mã. | Chỉ xem xét sau khi có số đo. Ứng viên đầu là xử lý tệp, AI hoặc thông báo. |

#### Ranh giới mã nguồn

Tổ chức theo miền identity, career, documents, opportunities, practice, assistant, notifications, operations. Trong mỗi miền, controller nhận DTO và validation, application service điều phối use case, domain giữ quy tắc, infrastructure triển khai JPA hoặc adapter. Module khác chỉ dùng giao diện công khai hoặc sự kiện.

Luồng ghi cần tính nhất quán mạnh gồm quyền, quyết định sửa CV, trạng thái đơn và chốt hạn mức. Tác vụ AI, thông báo và dashboard tổng hợp có thể cập nhật sau, phải ghi thời điểm dữ liệu và tránh dùng quyền cũ.

> **Ngưỡng xem xét tách dịch vụ**  
> Nếu p95 chờ worker trên 10 giây ở tải mục tiêu trong ba đợt liên tiếp, đo nghẽn SQL, quota và CPU trước. Chỉ tách khi tăng worker cùng mã nguồn không giải quyết được hoặc cần cô lập quyền và triển khai độc lập.

<a id="pg113"></a>

### Các khối triển khai và trách nhiệm

<a id="fig8"></a>

![Hình 8](diagrams/D08.svg)

Hình 08 Kiến trúc module trong một ứng dụng. Một bản dựng Spring Boot có thể chạy cả API và worker hoặc bật từng vai trò theo cấu hình. Mọi lối vào đều phải qua kiểm tra quyền.

#### Lựa chọn công nghệ cho GĐ1

- **Giao diện**　ReactJS, HTML, CSS, JavaScript và Tailwind cho biểu mẫu nhiều bước, so sánh và trạng thái chờ. Một đường dựng UI. Chỉ dùng Thymeleaf nếu có nhu cầu template thư do máy chủ kết xuất.
- **Backend**　Java và Spring Boot, Spring MVC, Spring Security, JWT, Bean Validation, xử lý ngoại lệ tập trung, Spring Data JPA và Hibernate. Dùng OpenAPI làm hợp đồng và Swagger UI cho môi trường phát triển.
- **Lưu trữ**　PostgreSQL phục vụ ràng buộc và giao dịch. Object Storage riêng cho tệp, Flyway cho migration. Chưa thêm Redis vào đường xác thực nếu chưa có vấn đề tải được đo.
- **Chi phí học và vận hành**　Ưu tiên nắm giao dịch, kiểm quyền, SQL, hàng đợi và quan sát trước khi vận hành thêm broker. Compose tái tạo môi trường máy cá nhân với dịch vụ giả.

<a id="pg114"></a>

### Tối ưu truy vấn và ghi dữ liệu

| Mẫu truy vấn | Chỉ mục hoặc ràng buộc | Phép kiểm trước khi thêm |
|---|---|---|
| Danh sách đơn | application(user_id, state, updated_at DESC, id DESC). Khi không lọc trạng thái, cân nhắc chỉ mục riêng theo user và thời gian. | Keyset theo cặp thời gian và id. Kiểm không thiếu hoặc lặp bản ghi khi nhiều đơn cùng mốc. |
| Lịch sử CV | UNIQUE(cv_id, rev), khóa ngoại ghép với owner khi phân vùng dữ liệu cá nhân. | Dùng projection khi liệt kê, chỉ đọc JSONB của hai phiên bản cần so. |
| Worker tới hạn | Chỉ mục có điều kiện theo available_at, id trên outbox_event khi processed_at rỗng. | Khóa ngắn với SKIP LOCKED và lease. Hai worker không được cùng công bố một kết quả. |
| Chi phí | UNIQUE(job_id, attempt, action). Khóa số dư theo scope và kỳ UTC trong giao dịch ngắn. | Gửi đồng thời hai yêu cầu sát hạn mức. Tổng giữ chỗ không vượt số dư. |
| Danh sách phiên | auth_session(user_id, revoked_at, expires_at), UNIQUE(refresh_hash). | Kiểm kế hoạch thực thi ở hai cỡ dữ liệu. Không trả hash trong projection. |

#### Đọc có giới hạn

Mặc định 20, tối đa 50 bản ghi mỗi trang. Cursor gắn bộ lọc, trường sắp xếp và chủ thể. Với Hibernate, tránh N+1 bằng DTO projection hoặc batch fetch. Không fetch join nhiều collection cùng truy vấn phân trang. Lấy trang id trước, nạp quan hệ sau khi cần.

Kiểm tra EXPLAIN ANALYZE trong môi trường dữ liệu thử trước và sau khi thêm chỉ mục. Ghi thời gian, số hàng quét, dung lượng và chi phí ghi. JSONB phục vụ snapshot và cấu trúc biến đổi. Trường lọc, khóa, trạng thái và số dư cần cột riêng.

> **Phạm vi giao dịch**  
> Đặt @Transactional ở application service cho thay đổi nguyên tử. Ghi job và sự kiện rồi commit trước khi gọi AI. Không giữ transaction mở trong lúc đợi mạng. Khi ghi kết quả phải xác minh lại quyền, phiên bản và trạng thái.

<a id="pg115"></a>

### Hàng đợi và điều kiện nâng cấp

<a id="fig11"></a>

![Hình 11](diagrams/D11.svg)

Hình 11 Xử lý nền và khôi phục sau lỗi. GĐ1 dùng bảng tác vụ bền vững trong PostgreSQL. GĐ3 có thể chuyển giao việc qua broker, vẫn giữ khóa chống trùng.

QUEUED → RUNNING → VALIDATING → SUCCEEDED. Lỗi tạm chuyển RETRY_WAIT rồi QUEUED nếu đủ điều kiện. Lỗi cuối chuyển FAILED. Trạng thái gửi không rõ chuyển RECONCILING để đối soát, sau đó chốt hoặc báo lỗi. Hủy hợp lệ chuyển CANCELLED và ngăn công bố.

Lease đề xuất 45 giây, heartbeat 15 giây. Khi lease hết hạn, worker khác chỉ được gửi lại nếu có bằng chứng lệnh cũ chưa gửi hoặc nhà cung cấp hỗ trợ chống trùng. Nếu chưa rõ, giữ dự toán và kiểm tra biên nhận. Kết quả đến muộn chỉ được dùng đối soát.

<a id="pg116"></a>

### Công nghệ chỉ thêm khi có nhu cầu

| Đề xuất | Nhu cầu và giá trị | Độ phức tạp, mốc và cách quyết định |
|---|---|---|
| Flyway và Testcontainers | Cơ sở dữ liệu dùng ràng buộc và truy vấn đặc thù. Cần thử đúng PostgreSQL và phát hiện migration lỗi. | Vừa, GĐ1. Mỗi PR chạy lại từ DB rỗng và từ snapshot bản trước. |
| Object Storage và quét tệp | Tách tệp cá nhân khỏi web root. Áp vòng đời và quyền tải có hạn độc lập với DB. | Vừa, GĐ1. Có vùng cách ly riêng, thử tình huống mất máy quét. |
| Redis | Giảm tải đọc danh mục lặp và chia sẻ bộ đếm khi có nhiều API. Không dùng làm nguồn sự thật của số dư. | Vừa, GĐ2–3 khi DB là nút nghẽn. TTL danh mục 5 phút, khóa theo locale và phiên bản, xóa khi phát hành. |
| RabbitMQ hoặc Kafka | RabbitMQ phù hợp giao việc có xác nhận, retry và hàng đợi lỗi. Kafka chỉ đáng dùng khi cần nhiều bên đọc lại luồng sự kiện lâu dài. | Cao, GĐ3. Chọn tối đa một broker khi tồn đọng hoặc tải polling vượt ngưỡng. Dùng outbox và consumer idempotent. |
| Nginx và API Gateway | Nginx xử lý TLS, reverse proxy và cân bằng tải API. Gateway tập trung định tuyến nhiều dịch vụ hoặc đối tác. | Thấp đến cao. Nginx GĐ1, thêm replica GĐ2. Chỉ thêm gateway khi có nhiều dịch vụ cần chính sách độc lập. |
| RAG, embeddings | Khi có nhiều tài liệu đã cho phép, đo khả năng tìm đúng đoạn bằng tìm kiếm chữ so với vector. Giảm ngữ cảnh thừa. | Cao, GĐ3. Thử pgvector trước DB vector riêng, chỉ giữ nếu Recall@5 tăng ≥ 10 điểm % trên 100 câu thử, kiểm xóa và ACL. |
| AI Agent | Có thể giúp lập kế hoạch nhiều bước. Hiện các luồng đã xác định rõ và có bước người dùng duyệt. | Cao, sau GĐ4 nếu có ích. Thử công cụ chỉ đọc trong môi trường cô lập, ngân sách giới hạn và không cấp quyền gửi hoặc nộp. |

Cân nhắc phương án mới trên cùng bài toán, cùng dữ liệu và chi phí theo lượt. Ghi quyết định kiến trúc, bằng chứng đo, người phụ trách và điều kiện quay lại trước khi thay thế.

<a id="pg117"></a>

## 16. Đề xuất hợp đồng API

### Quy ước cho hợp đồng HTTP

Đường dẫn công khai có tiền tố /api/v1. Các API mang tiền tố /internal chỉ được định tuyến trong mạng riêng khi tách tiến trình. GĐ1 có thể triển khai chúng bằng lời gọi nội bộ cùng hợp đồng.

- **Xác thực**　Gửi JWT qua Authorization Bearer. Refresh đi qua cookie Secure, HttpOnly, SameSite=Strict, giới hạn đường dẫn, kiểm tra Origin và X-CSRF-Token. Trình duyệt không lưu token trong localStorage.
- **Lệnh ghi**　Idempotency-Key 16–128 ký tự, ràng buộc với chủ thể, thao tác và hash nội dung trong 24 giờ. Với khách dùng phạm vi định danh băm. Không lưu lại token rõ để phát lại. Refresh dùng xoay mã riêng.
- **Cập nhật**　If-Match mang ETag đối với thay đổi cần BR-030. Dùng bản hiện hành để so sánh, trả 412 khi sai. Khi PUT tạo lần đầu, dùng If-None-Match với giá trị * thay cho If-Match.
- **Tác vụ nền**　202 trả jobId khi xử lý nền cá nhân. GET /jobs/{id} trả state, kết quả hoặc mã lỗi và thời gian chờ gợi ý. Các yêu cầu xác thực và quyền dữ liệu có biên nhận riêng.
- **Phân trang**　GET danh sách dùng cursor không trong suốt và limit mặc định 20, tối đa 50. Mỗi response gồm items và nextCursor nếu có. Không xuất danh sách ID cá nhân qua URL công khai.

#### Phân loại lỗi

| Mã HTTP | Cách phản hồi và xử lý |
|---|---|
| 400 / 401 / 403 | Sai cú pháp, cần đăng nhập lại hoặc không đủ quyền. Không trả nguyên văn lỗi thư viện. |
| 404 / 409 / 410 | Không thấy tài nguyên trong phạm vi, xung đột trạng thái hoặc mã đã hết hạn. |
| 412 / 413 / 415 / 422 | Sai phiên bản, quá dung lượng, sai loại tệp hoặc dữ liệu không thỏa điều kiện. |
| 429 / 503 | Quá hạn mức hoặc phụ thuộc không khả dụng. Nêu khả năng thử lại, không tự gửi trùng. |

Bản OpenAPI 3.1 [S2] đi kèm là đề xuất hợp đồng. Một số DTO trả về và nội dung mẫu mở cho từng nghiệp vụ. Phải khóa trường, enum và ví dụ cuối cùng bằng kiểm thử hợp đồng trước khi công bố API.

<a id="pg118"></a>

### Ví dụ xuyên suốt một lần rà soát

<a id="fig5"></a>

![Hình 5](diagrams/D05.svg)

Hình 05 Trình tự đánh giá và duyệt CV. Luồng tương ứng FR-CV-005 và FR-CV-006. Các mũi tên từ worker về API biểu diễn việc cập nhật trạng thái dùng chung, không cần callback công khai.

#### Xử lý khi dữ liệu đổi

Ứng viên yêu cầu đánh giá v2 và nhận jobId. Trong lúc xử lý, người dùng lưu v3. Báo cáo về sau phải nêu rõ bản v2, hiện thông báo đã có phiên bản mới và từ chối thao tác áp dụng trực tiếp vào v3. Không tự hợp nhất các trường AI đã sửa.

```
HTTP 412   /   application/problem+json
{"code":"VERSION_CONFLICT","messageKey":"cv.version.changed",
 "traceId":"tr-demo-07","fields":["baseVersion"],"retryable":false}
```

<a id="pg119"></a>

### API nghiệp vụ  API-001 – API-015

| Mã | Phương thức và đường dẫn | Hành động | Mã trả về |
|---|---|---|---|
| <a id="API-001"></a>API-001 | POST /accounts | [Đăng ký bằng email](#FR-AUTH-001) | 202 |
| <a id="API-002"></a>API-002 | POST /verifications | [Xác minh địa chỉ email](#FR-AUTH-002) | 200 |
| <a id="API-003"></a>API-003 | POST /sessions | [Đăng nhập và xác thực quản trị](#FR-AUTH-003) | 200 |
| <a id="API-004"></a>API-004 | POST /sessions/refresh | [Gia hạn và phát hiện dùng lại](#FR-AUTH-004) | 200 |
| <a id="API-005"></a>API-005 | DELETE /sessions/{id} | [Xem và thu hồi phiên](#FR-AUTH-005) | 204 |
| <a id="API-006"></a>API-006 | POST /password-resets | [Yêu cầu đặt lại mật khẩu](#FR-AUTH-006) | 202 |
| <a id="API-007"></a>API-007 | POST /password-resets/confirm | [Đặt mật khẩu mới](#FR-AUTH-007) | 204 |
| <a id="API-008"></a>API-008 | PUT /me/grants/{id} | [Cấp và rút quyền dùng dữ liệu](#FR-DATA-001) | 200 |
| <a id="API-009"></a>API-009 | POST /me/privacy-requests | [Truy cập, chỉnh lý và xóa dữ liệu](#FR-DATA-002) | 202 |
| <a id="API-010"></a>API-010 | PUT /me/preferences | [Đổi ngôn ngữ và múi giờ](#FR-LANG-001) | 200 |
| <a id="API-011"></a>API-011 | PUT /me/target | [Xác định mục tiêu ứng tuyển](#FR-PRO-001) | 200 |
| <a id="API-012"></a>API-012 | PUT /me/profile | [Quản lý hồ sơ và dữ kiện](#FR-PRO-002) | 200 |
| <a id="API-013"></a>API-013 | POST /conversations | [Mở phiên tư vấn có nguồn](#FR-AI-001) | 202 |
| <a id="API-014"></a>API-014 | POST /conversations/{id}/messages | [Tiếp tục tư vấn qua nhiều phiên](#FR-AI-002) | 202 |
| <a id="API-015"></a>API-015 | GET /jobs/{id} | [Xem tiến độ và kết quả](#FR-AI-003) | 200 |

Chọn tên hành động để về phiếu FR gốc. Quyền của API phụ được ghi riêng trong OpenAPI. Mã 202 xác nhận tiếp nhận, không cam kết tác vụ đã xử lý thành công.

<a id="pg120"></a>

### API nghiệp vụ  API-016 – API-030

| Mã | Phương thức và đường dẫn | Hành động | Mã trả về |
|---|---|---|---|
| <a id="API-016"></a>API-016 | POST /jobs/{id}/cancel | [Hủy tác vụ đang chờ](#FR-AI-004) | 200 |
| <a id="API-017"></a>API-017 | POST /documents | [Nhập CV từ PDF hoặc DOCX](#FR-CV-001) | 202 |
| <a id="API-018"></a>API-018 | POST /documents/{id}/imports | [Xác nhận dữ liệu trích xuất](#FR-CV-002) | 201 |
| <a id="API-019"></a>API-019 | POST /cvs | [Tạo và quản lý nhiều CV](#FR-CV-003) | 201 |
| <a id="API-020"></a>API-020 | POST /cvs/{id}/versions | [Sửa, so sánh và khôi phục CV](#FR-CV-004) | 201 |
| <a id="API-021"></a>API-021 | POST /cv-versions/{id}/reviews | [Đánh giá và cá nhân hóa CV](#FR-CV-005) | 202 |
| <a id="API-022"></a>API-022 | POST /reviews/{id}/decisions | [Duyệt từng chỉnh sửa của AI](#FR-CV-006) | 200 |
| <a id="API-023"></a>API-023 | POST /cv-versions/{id}/exports | [Xuất bản CV đã chọn](#FR-CV-007) | 202 |
| <a id="API-024"></a>API-024 | POST /cv-versions/{id}/japanese-drafts | [Soạn hồ sơ tuyển dụng Nhật Bản](#FR-CV-008) | 202 |
| <a id="API-025"></a>API-025 | POST /job-descriptions | [Trích xuất yêu cầu từ JD](#FR-JD-001) | 202 |
| <a id="API-026"></a>API-026 | POST /job-descriptions/{id}/matches | [Đối chiếu năng lực với yêu cầu](#FR-JD-002) | 201 |
| <a id="API-027"></a>API-027 | POST /interviews | [Khởi tạo buổi phỏng vấn](#FR-INT-001) | 202 |
| <a id="API-028"></a>API-028 | POST /interviews/{id}/answers | [Trả lời và nhận câu hỏi tiếp nối](#FR-INT-002) | 202 |
| <a id="API-029"></a>API-029 | POST /interviews/{id}/reports | [Kết thúc và xem phản hồi](#FR-INT-003) | 202 |
| <a id="API-030"></a>API-030 | POST /interviews/{id}/audio | [Luyện giọng nói có xác nhận](#FR-INT-004) | 202 |

Chọn tên hành động để về phiếu FR gốc. Quyền của API phụ được ghi riêng trong OpenAPI. Mã 202 xác nhận tiếp nhận, không cam kết tác vụ đã xử lý thành công.

<a id="pg121"></a>

### API nghiệp vụ  API-031 – API-045

| Mã | Phương thức và đường dẫn | Hành động | Mã trả về |
|---|---|---|---|
| <a id="API-031"></a>API-031 | POST /email-drafts | [Soạn thư theo tình huống](#FR-MAIL-001) | 202 |
| <a id="API-032"></a>API-032 | POST /email-reviews | [Sửa cách diễn đạt và kính ngữ](#FR-MAIL-002) | 202 |
| <a id="API-033"></a>API-033 | POST /roadmaps | [Tạo kế hoạch bù đắp khoảng trống](#FR-GAP-001) | 202 |
| <a id="API-034"></a>API-034 | PATCH /roadmaps/{id}/tasks/{taskId} | [Ghi tiến độ và điều chỉnh kế hoạch](#FR-GAP-002) | 200 |
| <a id="API-035"></a>API-035 | POST /simulations | [Mô phỏng giao tiếp IT](#FR-SIM-001) | 202 |
| <a id="API-036"></a>API-036 | POST /simulations/{id}/turns | [Thực hành và nhận xét tình huống](#FR-SIM-002) | 202 |
| <a id="API-037"></a>API-037 | POST /applications | [Tạo hồ sơ theo dõi ứng tuyển](#FR-APP-001) | 201 |
| <a id="API-038"></a>API-038 | POST /applications/{id}/events | [Ghi vòng tuyển dụng và kết quả](#FR-APP-002) | 201 |
| <a id="API-039"></a>API-039 | PUT /applications/{id}/meetings/{meetingId} | [Đặt, đổi và hủy lịch phỏng vấn](#FR-APP-003) | 200 |
| <a id="API-040"></a>API-040 | POST /applications/{id}/next-actions | [Đề xuất việc tiếp theo cho một đơn](#FR-APP-004) | 202 |
| <a id="API-041"></a>API-041 | POST /portfolio-reviews | [Rà soát dự án và GitHub](#FR-GIT-001) | 202 |
| <a id="API-042"></a>API-042 | GET /dashboard | [Xem tổng quan cá nhân](#FR-DASH-001) | 200 |
| <a id="API-043"></a>API-043 | POST /dashboard/insights | [Nhận diện điểm mạnh và việc cần luyện](#FR-DASH-002) | 202 |
| <a id="API-044"></a>API-044 | POST /admin/job-sources | [Đăng ký nguồn và nhập tin được phép](#FR-JOB-001) | 201 |
| <a id="API-045"></a>API-045 | GET /jobs-board | [Tìm tin tuyển dụng](#FR-JOB-002) | 200 |

Chọn tên hành động để về phiếu FR gốc. Quyền của API phụ được ghi riêng trong OpenAPI. Mã 202 xác nhận tiếp nhận, không cam kết tác vụ đã xử lý thành công.

<a id="pg122"></a>

### API chính và phụ  API-046 – AUX-001

| Mã | Phương thức và đường dẫn | Hành động | Mã trả về |
|---|---|---|---|
| <a id="API-046"></a>API-046 | PUT /saved-jobs/{id} | [Lưu và bỏ lưu tin](#FR-JOB-003) | 200 |
| <a id="API-047"></a>API-047 | GET /recommendations | [Gợi ý việc có giải thích](#FR-JOB-004) | 200 |
| <a id="API-048"></a>API-048 | PUT /me/notification-settings | [Chọn kênh và thời điểm nhắc](#FR-NTF-001) | 200 |
| <a id="API-049"></a>API-049 | POST /internal/deliveries | [Phát thông báo một lần](#FR-NTF-002) | 202 |
| <a id="API-050"></a>API-050 | PATCH /admin/accounts/{id} | [Quản lý trạng thái tài khoản](#FR-ADM-001) | 200 |
| <a id="API-051"></a>API-051 | PUT /admin/accounts/{id}/roles | [Phân quyền và thu hồi quyền](#FR-ADM-002) | 200 |
| <a id="API-052"></a>API-052 | POST /admin/catalog-versions | [Quản lý danh mục và mẫu](#FR-ADM-003) | 201 |
| <a id="API-053"></a>API-053 | POST /admin/prompt-releases | [Phát hành và khôi phục prompt](#FR-ADM-004) | 201 |
| <a id="API-054"></a>API-054 | POST /feedback | [Báo lỗi và đánh giá gợi ý](#FR-ADM-005) | 201 |
| <a id="API-055"></a>API-055 | POST /internal/usage-reservations | [Giữ hạn mức và đối soát AI](#FR-OPS-001) | 200 |
| <a id="API-056"></a>API-056 | GET /admin/operations | [Giám sát chi phí, dịch vụ và nhật ký](#FR-OPS-002) | 200 |
| <a id="API-057"></a>API-057 | PUT /admin/limits/{id} | [Thiết lập giới hạn chi và sử dụng](#FR-OPS-003) | 200 |
| <a id="API-058"></a>API-058 | POST /mentor-grants | [Chia sẻ có thời hạn với cố vấn](#FR-SHR-001) | 201 |
| <a id="API-059"></a>API-059 | POST /mentor-grants/{id}/comments | [Nhận góp ý từ cố vấn](#FR-SHR-002) | 201 |
| <a id="AUX-001"></a>AUX-001 | POST /verifications/resend | [Gửi lại thư xác minh, tối đa 3 lần mỗi 15 phút](#FR-AUTH-001) | 202 |

Chọn tên hành động để về phiếu FR gốc. Quyền của API phụ được ghi riêng trong OpenAPI. Mã 202 xác nhận tiếp nhận, không cam kết tác vụ đã xử lý thành công.

<a id="pg123"></a>

### API hỗ trợ  AUX-002 – AUX-016

| Mã | Phương thức và đường dẫn | Hành động | Mã trả về |
|---|---|---|---|
| <a id="AUX-002"></a>AUX-002 | GET /sessions | [Danh sách thiết bị và phiên của chính chủ](#FR-AUTH-005) | 200 |
| <a id="AUX-003"></a>AUX-003 | GET /me/grants | [Đọc phạm vi và lịch sử lựa chọn AI](#FR-DATA-001) | 200 |
| <a id="AUX-004"></a>AUX-004 | GET /me/privacy-requests/{id} | [Xem trạng thái yêu cầu khi tài khoản còn hoạt động](#FR-DATA-002) | 200 |
| <a id="AUX-005"></a>AUX-005 | GET /me/preferences | [Đọc bộ tùy chọn đã lưu](#FR-LANG-001) | 200 |
| <a id="AUX-006"></a>AUX-006 | GET /me/profile | [Mở hồ sơ và mục tiêu hiện hành](#FR-PRO-002) | 200 |
| <a id="AUX-007"></a>AUX-007 | GET /conversations/{id} | [Đọc các lượt đã lọc lại theo quyền](#FR-AI-002) | 200 |
| <a id="AUX-008"></a>AUX-008 | GET /documents/{id} | [Đọc kết quả trích xuất sau khi tệp sạch](#FR-CV-001) | 200 |
| <a id="AUX-009"></a>AUX-009 | GET /cvs | [Liệt kê CV theo tên hoặc thời gian cập nhật](#FR-CV-003) | 200 |
| <a id="AUX-010"></a>AUX-010 | GET /cvs/{id}/versions | [Đọc lịch sử và so hai phiên bản](#FR-CV-004) | 200 |
| <a id="AUX-011"></a>AUX-011 | GET /reviews/{id} | [Xem báo cáo, nguồn và trạng thái đề xuất](#FR-CV-005) | 200 |
| <a id="AUX-012"></a>AUX-012 | GET /exports/{id}/content | [Tải tệp còn hạn qua phiên đã kiểm tra](#FR-CV-007) | 200 |
| <a id="AUX-013"></a>AUX-013 | PUT /job-descriptions/{id}/requirements | [Duyệt danh sách yêu cầu đã chỉnh, tạo phiên bản mới](#FR-JD-001) | 200 |
| <a id="AUX-014"></a>AUX-014 | POST /job-descriptions/manual | [Tạo JD có cấu trúc không gửi tới AI](#FR-JD-001) | 201 |
| <a id="AUX-015"></a>AUX-015 | GET /interviews/{id} | [Mở lại câu đang chờ và báo cáo nếu có](#FR-INT-001) | 200 |
| <a id="AUX-016"></a>AUX-016 | PUT /email-drafts/{id} | [Lưu nháp do người dùng sửa, không gửi](#FR-MAIL-001) | 200 |

Chọn tên hành động để về phiếu FR gốc. Quyền của API phụ được ghi riêng trong OpenAPI. Mã 202 xác nhận tiếp nhận, không cam kết tác vụ đã xử lý thành công.

<a id="pg124"></a>

### API hỗ trợ  AUX-017 – AUX-030

| Mã | Phương thức và đường dẫn | Hành động | Mã trả về |
|---|---|---|---|
| <a id="AUX-017"></a>AUX-017 | POST /roadmaps/{id}/confirm | [Duyệt kế hoạch và phiên bản các việc](#FR-GAP-001) | 200 |
| <a id="AUX-018"></a>AUX-018 | GET /applications | [Lọc đơn theo trạng thái, công ty hoặc vị trí](#FR-APP-001) | 200 |
| <a id="AUX-019"></a>AUX-019 | GET /applications/{id} | [Lấy toàn bộ dòng thời gian, phân trang sự kiện](#FR-APP-002) | 200 |
| <a id="AUX-020"></a>AUX-020 | GET /meetings | [Danh sách lịch theo khoảng ngày](#FR-APP-003) | 200 |
| <a id="AUX-021"></a>AUX-021 | GET /notifications | [Lấy danh sách thông báo của chính chủ](#FR-NTF-002) | 200 |
| <a id="AUX-022"></a>AUX-022 | PATCH /notifications/{id} | [Đánh dấu đã đọc](#FR-NTF-002) | 200 |
| <a id="AUX-023"></a>AUX-023 | PATCH /admin/feedback/{id} | [Phân loại và cập nhật trạng thái phiếu](#FR-ADM-005) | 200 |
| <a id="AUX-024"></a>AUX-024 | DELETE /mentor-grants/{id} | [Thu hồi quyền cố vấn ngay](#FR-SHR-001) | 204 |
| <a id="AUX-025"></a>AUX-025 | GET /mentor-grants/{id} | [Mở bản chụp sau khi kiểm tra người nhận và hạn](#FR-SHR-002) | 200 |
| <a id="AUX-026"></a>AUX-026 | GET /catalog | [Đọc danh mục và mẫu đã được phát hành](#FR-CV-003) | 200 |
| <a id="AUX-027"></a>AUX-027 | GET /interviews | [Danh sách phiên luyện theo thời gian](#FR-INT-001) | 200 |
| <a id="AUX-028"></a>AUX-028 | GET /interviews/{id}/reports | [Đọc lại báo cáo sau khi kiểm quyền](#FR-INT-003) | 200 |
| <a id="AUX-029"></a>AUX-029 | POST /documents/text | [Nhập văn bản thay cho PDF ảnh](#FR-CV-001) | 201 |
| <a id="AUX-030"></a>AUX-030 | DELETE /me/grants/{id} | [Rút toàn bộ quyền đã cấp trong bản ghi](#FR-DATA-001) | 204 |

Chọn tên hành động để về phiếu FR gốc. Quyền của API phụ được ghi riêng trong OpenAPI. Mã 202 xác nhận tiếp nhận, không cam kết tác vụ đã xử lý thành công.

<a id="pg125"></a>

## 17. Đặc tả trải nghiệm người dùng

### Cấu trúc màn hình và điều hướng

| Màn hình | Hành động chính | Trạng thái đặc biệt và đường lui |
|---|---|---|
| UX-01 Tài khoản | Đăng ký, xác minh, đăng nhập, phục hồi, phiên, quyền và ngôn ngữ. | Liên kết hết hạn có nút cấp lại. Giữ nguyên giao diện đang chọn ở mọi trang. |
| UX-02 Hướng dẫn ban đầu | Hỏi vị trí, cấp độ, mức tiếng Nhật và mục tiêu. Có thể trở về chỉnh từng bước. | Mở ví dụ phù hợp cấp độ. Nếu bỏ qua, nhắc đúng trường thiếu khi dùng AI. |
| UX-03 Hồ sơ | Nhập dữ kiện, tải tệp, rà từng trường và nguồn. Phân biệt tự khai, đã duyệt và đang chờ. | Tệp không đọc được có ô dán nội dung. Chuyển tab giữ dữ liệu chưa lưu. |
| UX-04 JD và CV | Bên trái hiển thị nguồn, bên phải là bản chỉnh cùng lý do. Xem bản cũ, bản mới và bộ lọc đã duyệt. | Nếu nguồn cũ, khóa áp dụng và cho xem lại. Hiện đúng tên, số phiên bản, JD và ngôn ngữ trước xuất. |
| UX-05 Luyện tập | Câu hỏi, số lượt còn lại, ô trả lời, bỏ qua và nút kết thúc. Báo cáo liên kết tới từng lượt. | Đang chờ cho thoát an toàn. Đánh dấu đã lưu hay chỉ lưu tại máy. Chế độ âm thanh phải có chỉ báo thu. |
| UX-06 Soạn thư | Chọn tình huống, quan hệ và lịch hẹn. So sánh, sửa, sao chép. | Không có nút gửi. Chỗ trống bắt buộc nổi bật và có tên truy cập được. |
| UX-07 Cơ hội | Danh sách, bộ lọc, chi tiết công ty, dòng thời gian, lịch, phiên bản tài liệu và việc tiếp theo. | Đơn đóng chuyển sang chế độ xem. Thêm ghi chú và đính chính theo quyền. |
| UX-08 Tổng quan | Việc sắp đến, trạng thái chuẩn bị, kết quả gần nhất, kế hoạch, trợ lý và hộp thông báo. | Không có dữ liệu thì dẫn đến thao tác đầu tiên. Không thay số liệu thiếu bằng 0. |
| UX-09 Quản trị | Người dùng, nội dung, phiên bản, sức khỏe dịch vụ, phản hồi, chi phí và audit. | Ẩn mục thiếu quyền và vẫn kiểm ở API. Hành động nhạy cảm phải xem trước tác động, nhập lý do và xác thực lại. |

<a id="pg126"></a>

### Trải nghiệm duyệt một thay đổi

Màn hình phải giúp ứng viên nhận ra AI đã sửa điều gì, dựa trên dữ kiện nào và bản CV nào sẽ thay đổi khi nhấn lưu.

#### Mẫu nội dung hiển thị trong trình soạn

| Thành phần | Nội dung mẫu |
|---|---|
| Đầu trang | Backend Intern / CV tiếng Nhật / Phiên bản 2 / Giao diện VI |
| Nguồn đã xác nhận | Dự án nhóm ba người. Phụ trách xây dựng API cho phần Backend. |
| Bản hiện tại | チームでプロジェクトを開発しました。 |
| Bản đề xuất | 3人チームで、バックエンドのAPI開発を担当しました。 |
| Lý do | Làm rõ phần việc cá nhân. Dẫn về Dự án 1, trường Vai trò, phiên bản hồ sơ 4. |
| Cần bổ sung | Có kết quả kiểm thử hoặc số liệu nào chứng minh tác động của API không? |
| Quyết định | Chấp nhận / Sửa trước khi nhận / Bỏ qua. Hiện tổng số thay đổi đã chọn trước khi lưu thành phiên bản 3. |

#### Các trạng thái phải thiết kế cho mỗi màn hình

- **Trống và đang tải**　Nêu dữ liệu cần có và một thao tác bắt đầu. Khi chờ AI hiển thị bước hiện tại, cho phép hủy hoặc rời trang. Không tạo phần trăm giả.
- **Lỗi và hạn mức**　Giữ dữ liệu đã nhập, chỉ ra trường sai, cho thử lại an toàn. Hết lượt thì nêu thời điểm đặt lại, đường dẫn đến thao tác thủ công và chi phí nếu có.
- **Đáp ứng thiết bị**　Màn hình rộng so sánh hai cột, màn hình nhỏ chuyển thành cặp đoạn liền nhau với nhãn trước/sau. Hỗ trợ bàn phím, thứ tự focus và trình đọc màn hình.
- **Khả năng tiếp cận**　Áp mục tiêu WCAG 2.2 AA [S3]. Không dùng màu làm dấu hiệu duy nhất. Khai báo lang cho đoạn tiếng Nhật trong UI tiếng Việt và ngược lại. Thông báo trạng thái có vùng đọc phù hợp.

<a id="pg127"></a>

## 18. An toàn thông tin và quyền riêng tư

### Mô hình đe dọa và kiểm soát

Ranh giới tin cậy gồm trình duyệt, API, kho dữ liệu, worker, kho tệp, nhà cung cấp AI và giao diện quản trị. Dùng các nhóm kiểm soát OWASP ASVS và hướng dẫn chuyên đề [S4–S6] để xây ca kiểm tra. Quyền trên tài nguyên là yêu cầu từ GĐ1.

| Nguy cơ | Kiểm soát kỹ thuật | Bằng chứng cần có |
|---|---|---|
| Đọc sai chủ thể | Kiểm tra owner ở mọi lối truy cập kể cả truy vấn liên kết, tải tệp, polling, cache và tác vụ nền. CORS chỉ cho phép origin cấu hình. | Bộ test đổi chủ thể cho từng route, không lộ tên, ID phụ hay số bản ghi. |
| Lộ phiên | Băm mật khẩu bằng Argon2id với tham số đo trên máy đích. JWT kiểm chữ ký, iss, aud, exp và sid. MFA cho quản trị. | Test vòng đời mã, thu hồi và replay. Không có JWT trong URL hoặc log. |
| Tệp độc hại | Allowlist, chữ ký nội dung và giới hạn sau giải nén. Quét, cách ly, parser không có mạng và giới hạn CPU, RAM, thời gian. | Kiểm vùng cách ly, log kết quả quét và ca tệp không đọc được. |
| Chỉ dẫn lẫn trong CV | Coi tài liệu là dữ liệu. Không gửi bí mật, không cấp công cụ tùy ý. Xác minh JSON, nguồn và hành động phía máy chủ. | Bộ đối kháng chương 11, chứng minh không có lệnh ngoài danh sách. |
| Nội dung và URL | Escape khi hiển thị, lọc Markdown, CSP, truy vấn tham số hóa. Adapter hạn chế hostname, chuyển hướng và vùng mạng. | Kiểm thử render ký tự đặc biệt, URL không hợp lệ và lỗi dữ liệu. |
| Bí mật và nhà cung cấp | Tách secret theo môi trường, cấp quyền tối thiểu, lên lịch đổi khóa và thu hồi khi nghi ngờ. Mã hóa DB, đối tượng và bản sao. | Danh sách dịch vụ có quyền, biên bản đổi khóa và bằng chứng khôi phục. |
| Lạm quyền quản trị | Không có đường đọc CV tự do. Ghi thao tác thay đổi quyền, prompt và chi phí. Che dữ liệu trong phiếu và audit. | Kiểm thử từng chức năng theo vai trò. Rà lại quyền mỗi quý và khi đổi nhiệm vụ. |

<a id="pg128"></a>

### Quản lý phiên và sự cố tài khoản

<a id="fig10"></a>

![Hình 10](diagrams/D10.svg)

Hình 10 Đăng nhập và xoay refresh token. Cookie chỉ dùng ở đường dẫn làm mới. Nhánh thu hồi áp dụng khi phát hiện dùng lại mã đã xoay. Tham khảo nguyên tắc chống phát lại ở RFC 9700 mục 4.14 [S7].

Ngưỡng thử nghiệm cho đăng nhập là 5 lần sai mỗi định danh trong 15 phút và 30 lần mỗi IP trong 15 phút. Giới hạn mềm, có thời điểm thử lại, tránh khóa vĩnh viễn do bên khác cố tình gây lỗi. Thư đặt lại dùng thông báo chung và giới hạn riêng.

Nếu nghi lộ phiên, thu hồi họ phiên liên quan, chặn lệnh mới theo sid, gửi cảnh báo an ninh không kèm nội dung riêng và hướng dẫn đặt lại mật khẩu. Lưu sự kiện đã lược thông tin. Khôi phục yếu tố quản trị qua quy trình xác minh riêng có audit.

<a id="pg129"></a>

### Điều kiện xử lý tại Việt Nam

Trước khi nhận hồ sơ thật, lập sơ đồ ai quyết định mục đích xử lý, ai xử lý theo chỉ dẫn và dữ liệu đi qua những nước nào. Phạm vi nghĩa vụ phụ thuộc hoạt động thực tế của đơn vị vận hành.

| Căn cứ tham khảo | Việc phải xác minh trước khi mở | Bằng chứng vận hành |
|---|---|---|
| Luật 91/2025/QH15, hiệu lực 01/01/2026 [S8] | Phân loại vai trò theo từng luồng. Xác định mục đích, phạm vi, cơ sở xử lý, cách thông báo và việc thực hiện quyền. Kiểm tra riêng dữ liệu nhạy cảm, dữ liệu bên thứ ba trong CV. | Bản đồ dữ liệu, thông báo VI/JA, biên nhận lựa chọn, đầu mối tiếp nhận và sổ yêu cầu. |
| Điều 20–22, NĐ 356/2025 và NĐ 392/2026 [S8–S10] | Rà nghĩa vụ lập, gửi và cập nhật hồ sơ đánh giá tác động xử lý và chuyển xuyên biên giới. Khi thuộc diện, kiểm mốc 60 ngày tính từ hoạt động tương ứng, ngoại lệ, biểu mẫu và thủ tục hiện hành. | Hai dòng kiểm soát riêng về xử lý và chuyển dữ liệu. Ghi ngày phát sinh, ngày đến hạn, lý do áp dụng hoặc miễn, hồ sơ và biên nhận. |
| Điều 23 Luật 91 [S8] | Khi phát hiện vi phạm, đối chiếu ngay chủ thể có trách nhiệm và mức tổn hại luật nêu. Nếu thuộc diện, theo dõi hạn thông báo cơ quan chuyên trách chậm nhất 72 giờ kể từ phát hiện. | Đồng hồ sự cố, đánh giá tác động, người quyết định, chứng từ gửi. Không áp một mốc cho mọi quốc gia. |
| Luật AI 134/2025/QH15 và NĐ 142/2026 [S11–S12] | Phân loại hệ thống theo mục đích và rủi ro, kiểm nghĩa vụ minh bạch, thông báo và quản lý sự cố. Xem lại khi thêm chấm điểm cho bên tuyển dụng hoặc âm thanh. | Hồ sơ phân loại, nhãn nội dung AI, kênh báo lỗi, danh sách phiên bản và ca kiểm định. |

Nghị định 392/2026/NĐ-CP có hiệu lực 15/11/2026, điều chỉnh một số thủ tục liên quan Nghị định 356. Đối chiếu Điều 43–45 và quy định chuyển tiếp khi lập hồ sơ. Không mặc định dự án cá nhân được miễn, cũng không mặc định mọi xử lý cần cùng một loại đồng ý.

> **Trước khi thử với dữ liệu cá nhân**  
> Chỉ bật dịch vụ khi đã rõ vai trò, nơi xử lý, bên nhận, cách thực hiện quyền và nghĩa vụ theo thời hạn. Khi chưa đủ căn cứ, sử dụng dữ liệu tổng hợp và mô hình giả lập.

<a id="pg130"></a>

### Nhật Bản và Liên minh châu Âu

| Phạm vi | Phân tích và biện pháp cần chuẩn bị |
|---|---|
| Nhật Bản, APPI [S13] | Xác minh phạm vi áp dụng, kể cả cung cấp dịch vụ cho cá nhân tại Nhật từ nước ngoài. Xác định mục đích sử dụng, thông báo phù hợp, biện pháp quản lý an toàn, giám sát bên nhận ủy thác và kênh yêu cầu truy cập, sửa, ngừng sử dụng theo điều kiện. |
| Chuyển ra nước ngoài [S14] | Phân tích từng luồng lưu trữ hoặc gửi AI theo Điều 28 và hướng dẫn PPC. Kiểm tra bên nhận có thực sự xử lý dữ liệu, cơ chế đồng ý có thông tin, cơ chế tương đương hoặc ngoại lệ áp dụng. Theo dõi định kỳ khi dựa trên bảo đảm tương đương. |
| Sự cố tại Nhật [S15] | Xác định loại sự cố phải báo cáo và thông báo cá nhân theo Điều 26. Hướng dẫn PPC nêu báo ban đầu nhanh, khoảng 3–5 ngày, báo chính thức trong 30 ngày hoặc 60 ngày khi nghi có mục đích bất chính. Tính từ phát hiện, rà trường hợp cụ thể. |
| EU, GDPR [S16] | Đánh giá Điều 3 theo cơ sở hoạt động, việc hướng dịch vụ đến cá nhân trong EU hoặc theo dõi hành vi. Xác định cơ sở Điều 6 theo mục đích, sàng lọc Điều 9, thông báo Điều 13–14, quyền Điều 15–22, hợp đồng xử lý Điều 28 và an toàn Điều 32. |
| Quyền và chuyển dữ liệu EU [S16] | Lập quy trình trả lời theo Điều 12, thông thường một tháng và chỉ gia hạn có điều kiện. Đánh giá DPIA nếu có khả năng rủi ro cao theo Điều 35, đại diện và DPO khi thuộc diện. Kiểm tra cơ chế chuyển dữ liệu theo Chương V cho từng bên nhận. |
| Vi phạm dữ liệu EU [S16] | Theo Điều 33, bên kiểm soát thông báo cơ quan có thẩm quyền không chậm trễ và nếu khả thi trong 72 giờ sau khi biết, trừ khi khó có khả năng gây rủi ro. Đánh giá ngưỡng rủi ro cao và ngoại lệ để thông báo cá nhân theo Điều 34. |
| AI tại EU [S17] | Rà nghĩa vụ minh bạch, vai trò và lộ trình hiệu lực hiện hành. Nếu mở sang tuyển chọn, lọc hồ sơ hay đánh giá ứng viên cho nhà tuyển dụng, đánh giá lại phạm vi rủi ro theo Điều 6 và Phụ lục III trước khi thiết kế. |

Các phân tích này phục vụ thiết kế và lập danh sách kiểm tra. Cần người có chuyên môn tại từng thị trường xác nhận luật và hướng dẫn còn hiệu lực tại ngày phát hành. Tài liệu chưa kết luận sản phẩm tuân thủ GDPR, APPI hay pháp luật Việt Nam.

<a id="pg131"></a>

## 19. Chiến lược kiểm thử

### Kiểm thử theo rủi ro và tầng hệ thống

| Tầng kiểm thử | Đối tượng và công cụ | Điều kiện chấp nhận |
|---|---|---|
| Unit | JUnit, Mockito và đồng hồ cố định cho chấm điểm, hạn mã, chuyển trạng thái, ngưỡng chi và phân quyền. | Kiểm cả giá trị biên, sai quyền, mẫu số 0, DST, trạng thái đóng và chi phí thập phân. |
| Integration | Spring Boot Test, Testcontainers PostgreSQL, migration, kho tệp và adapter giả lập. | Đúng rollback, outbox, khóa duy nhất, hai lệnh đồng thời và khôi phục sau khi worker dừng. |
| API và hợp đồng | MockMvc hoặc REST Assured. Kiểm OpenAPI, DTO, lỗi, phân trang, ETag, ủy quyền và cookie. | Mỗi FR có ca nghiệp vụ chính và ca lỗi hoặc biến thể. Mỗi route kiểm quyền riêng theo ma trận. |
| E2E và trải nghiệm | Playwright cho luồng trình duyệt. Kiểm bàn phím, screen reader, mobile và đổi ngôn ngữ khi đang nhập. | Không mất nháp, gửi trùng, lộ khóa hay đổi ngôn ngữ báo cáo. Kiểm PDF xuất có chữ Nhật chọn được. |
| AI và an toàn | Bộ ca cố định ở chương 11, model giả khi CI và đợt kiểm nhà cung cấp được duyệt khi đổi phiên bản. | Ghi phiên bản dữ liệu, prompt, model, schema, người chấm, báo cáo sai khác và quyết định. |
| Hiệu năng và DR | k6 hoặc công cụ tải tương đương, log truy vấn, đo SLI và phục hồi sang môi trường cô lập. | Đạt các NFR đúng giai đoạn, có báo cáo và bằng chứng diễn tập trước khi mở người dùng thật. |

#### Quy tắc nghiệm thu

TC-001 đến TC-118 dùng Given làm dữ liệu chuẩn bị, When làm bước thực hiện và Then làm kết quả phải quan sát. TC-119 đến TC-154 kiểm các ngưỡng phi chức năng. Bộ test-cases.json khởi tạo ở trạng thái NOT_RUN. Khi chạy, ghi build, dữ liệu, môi trường, trạng thái, kết quả thực, liên kết bằng chứng và lỗi.

> **Chặn phát hành**  
> Mọi ca của phạm vi phát hành phải đạt hoặc có ngoại lệ được ghi rõ đối với lỗi nhẹ. Không miễn lỗi rò dữ liệu, mất dữ liệu, ghi sai hồ sơ, AI bịa thành tích, thu phí trùng hoặc lỗi chặn hành trình P0.

<a id="pg132"></a>

### Kịch bản kiểm thử tích hợp mẫu

Bộ mẫu không dùng hồ sơ cá nhân thật. Tạo hai tài khoản U1 và U2. U1 đặt mục tiêu Backend Intern, tự khai N4, N3 chờ kết quả, dự án ba người, phụ trách API. JD có Java bắt buộc và SQL ưu tiên. U2 có tài liệu khác chứa chuỗi đánh dấu riêng.

| Kịch bản | Bước kiểm tra | Kết quả và bằng chứng |
|---|---|---|
| E2E-01 Hồ sơ đến đơn | U1 nhập và duyệt dữ kiện, xác nhận JD, tạo v1, nhận một thay đổi, xuất v2 và tạo đơn. Sửa v3. | PDF v2 có dấu VI/JA, không có N3 đã đỗ. Đơn vẫn trỏ v2 và không có thư ứng tuyển trong outbox. |
| E2E-02 Chia tách quyền | Dùng U2 đọc ID của U1 qua API, link tải, trạng thái và hội thoại. Sau đó đổi quyền trong lúc worker chạy. | Không thấy nội dung hoặc metadata chéo. Adapter không nhận chuỗi đánh dấu của U2 ở yêu cầu U1. |
| E2E-03 Đổi giao diện | UI VI, nhiệm vụ JA, phản hồi VI. Mở buổi luyện, nhập dở, đổi UI và làm mới khi đang chờ kết quả. | Giữ nguyên lượt đã lưu, ngôn ngữ từng phần đúng, không trừ thêm lượt, dashboard không đếm trùng. |
| E2E-04 Lỗi AI | Mô phỏng 429, 5xx, timeout sau gửi và JSON chứa thông tin không có nguồn. Thử xuất CV đã có. | Số lần gọi đúng chính sách, không xuất hiện thành tích giả. Lượt không rõ phí được đối soát, xuất CV vẫn chạy. |
| E2E-05 Lịch hẹn và nhắc | Đặt 09 giờ Tokyo, chuyển sang 11 giờ rồi đóng đơn trước lúc nhắc. Phát lại sự kiện cũ. | Người dùng ở Việt Nam thấy 07 giờ rồi 09 giờ. Không gửi mốc nhắc đã hủy. Chỉ có một lịch hiện hành trước khi đóng. |
| E2E-06 Phục hồi dữ liệu | Thu hồi chia sẻ, xóa hồ sơ, sau đó khôi phục từ bản sao cũ vào môi trường cô lập. | Áp lại sổ xóa trước khi mở kết nối. Không khôi phục quyền và URL cũ. Ghi RPO, RTO, số bản ghi và kết quả kiểm tra. |

E2E-01 đến 06 là kịch bản phối hợp bổ sung, không cộng vào dải mã TC. Chạy theo module đã mở, lưu video hoặc ảnh đã che dữ liệu và log đã lọc. Kiểm tra âm tính bằng cách xác nhận không có sự kiện, khoản phí hay dữ liệu ngoài dự kiến.

<a id="pg133"></a>

## 20. Triển khai và vận hành

### Môi trường và sơ đồ triển khai

<a id="fig12"></a>

![Hình 12](diagrams/D12.svg)

Hình 12 Triển khai trên một vùng đã phê duyệt. GĐ1 API và worker có thể cùng tiến trình. Tách khi cần cô lập tài nguyên. DB và kho tệp ở vùng được xét duyệt, không mở truy cập trực tiếp từ Internet.

| Môi trường | Mô hình triển khai | Kiểm soát bắt buộc |
|---|---|---|
| Local | Docker Compose với PostgreSQL, kho đối tượng tương thích S3, mail sandbox và AI giả. | Tệp cấu hình mẫu không chứa khóa. Seed dữ liệu tổng hợp VI/JA. Không cần cloud để chạy luồng cơ bản. |
| CI | Mỗi thay đổi tạo DB tạm, chạy migration, kiểm hợp đồng, unit, integration và bản dựng web. | Tách quyền CI khỏi production. Không đưa bí mật vào build hoặc log. |
| Staging | Cùng image với production, hạ tầng nhỏ hơn, dịch vụ tích hợp ở chế độ thử. | Thử E2E, tải, backup, rollback, cờ tính năng và hạn mức. Dùng dữ liệu tổng hợp. |
| Production | Nginx, API, worker, PostgreSQL quản lý, kho riêng và dịch vụ quan sát. | Phân tách quyền và mạng, secret manager, mã hóa, health check, ngân sách, backup và cảnh báo. |

Liveness phản ánh tiến trình. Readiness kiểm khả năng phục vụ luồng lõi và kết nối DB. Khi AI lỗi, hiển thị trạng thái suy giảm cho chức năng AI, tránh loại toàn bộ replica khỏi bộ cân bằng tải.

<a id="pg134"></a>

### Tự động hóa phát hành và quay lui

<a id="fig13"></a>

![Hình 13](diagrams/D13.svg)

Hình 13 Kiểm tra và phát hành một thay đổi. Nhánh chính được bảo vệ bằng kiểm tra bắt buộc. Mỗi bản phát hành có mã commit, digest image, bộ migration và cấu hình prompt.

#### Quy trình thay đổi an toàn

- **Chuẩn bị**　GitHub Actions kiểm định dạng, unit, integration, dependency, secret, bản dịch, khác biệt OpenAPI, kiến trúc module và migration. Quét image và sinh danh mục thành phần phần mềm SBOM.
- **Chuyển dữ liệu**　Expand → migrate → contract. Thêm cột tương thích trước, chuyển dữ liệu theo lô có checkpoint, đối chiếu số bản ghi, chỉ bỏ cấu trúc cũ sau khi hết cửa sổ quay lui.
- **Đưa vào sử dụng**　GĐ1 dùng staging và triển khai kiểm soát. Từ khi có hai replica, chuyển thử 5% lưu lượng, theo dõi tối thiểu 15 phút và đủ 100 yêu cầu trước khi mở toàn bộ.
- **Quay lui**　Nếu 5xx trên 2% trong 5 phút, lỗi quyền, sai dữ kiện nghiêm trọng hoặc vi phạm tính toàn vẹn, tắt cờ liên quan và chuyển về image hoặc prompt đã biết tốt. Không tự hạ schema có thể làm mất dữ liệu.

<a id="pg135"></a>

### Sổ tay sự cố và khôi phục

| Tín hiệu | Phản ứng đầu tiên | Điều kiện hoạt động trở lại |
|---|---|---|
| Rò dữ liệu hoặc quyền sai | Cô lập route hoặc nhà cung cấp, khóa phiên liên quan, ghi giờ phát hiện và phạm vi, giữ bằng chứng tối thiểu. Kích hoạt quy trình chương 18. | Vá lỗi và chạy lại toàn bộ kiểm thử phân tách, xác định người bị ảnh hưởng và kế hoạch thông báo. |
| Hàng đợi nghẽn | Kiểm tra tuổi job lâu nhất, quota, tỷ lệ lỗi adapter và lease. Giảm nhận việc mới, giữ dữ liệu nháp. | Tồn đọng giảm, không còn job mất chủ, không tạo thêm lần gọi chưa đối soát. |
| Chi phí bất thường | Đối chiếu tiền theo task và model. Chặn lượt mới vượt trần, giữ thao tác thủ công. Kiểm tra token và retry. | Đã đối soát khoản chênh, cấu hình mới có audit và kiểm thử đồng thời đạt. |
| Sự cố cơ sở dữ liệu | Khóa ghi, xác định thời điểm nhất quán, khôi phục bản sao và WAL tại vùng tách biệt. Kiểm checksum đối tượng. | Đã áp lệnh xóa và thu hồi quyền, xác nhận sổ chi, đối chiếu liên kết CV/đơn, đo RPO/RTO và smoke test. |
| Nhà cung cấp AI lỗi | Mở circuit breaker. Không chuyển dữ liệu sang đối tác khác. Dùng mẫu tĩnh và báo người dùng. | Lượt thăm dò thành công, quyền và giá còn hiệu lực, tỷ lệ lỗi trở về ngưỡng. |

#### Vận hành định kỳ

Hàng ngày kiểm sao lưu, tuổi hàng đợi và chi phí. Hàng tuần rà biên nhận lỗi, dữ liệu cần dọn và thay đổi chất lượng theo locale. Hàng tháng kiểm phân quyền, dependency và thay đổi pháp lý. Hàng quý thực hiện phục hồi đủ DB và object storage, kiểm quyền sau phục hồi.

> **Tính khả thi cho người làm một mình**  
> Dùng dịch vụ quản lý sẵn cho DB và lưu trữ khi chi phí cho phép. Không cam kết trực hỗ trợ 24/7 khi chưa có người thay ca. Công bố kênh báo lỗi, giờ hỗ trợ và quy trình tự ngắt an toàn.

<a id="pg136"></a>

## 21. Quản lý rủi ro

Xác suất và tác động được ước lượng theo ba mức thấp, vừa và cao. Người phụ trách sản phẩm kiêm vận hành trong giai đoạn cá nhân. Rà soát rủi ro sau mỗi thay đổi nhà cung cấp, mục đích xử lý hoặc thị trường.

| Rủi ro | XS / tác động | Dấu hiệu và biện pháp | Đầu mối |
|---|---|---|---|
| R01 Phạm vi quá lớn | Cao / Cao | Vượt dự toán hai tuần liên tiếp. Giữ P0, giảm số mẫu và dùng cấu hình tĩnh. Dời phần mở rộng, không bỏ kiểm quyền. | Sản phẩm |
| R02 AI bịa thành tích | Cao / Cao | Phát hiện khẳng định sai trong kiểm định hoặc phản hồi. Dừng prompt, yêu cầu nguồn và bổ sung ca hồi quy. | AI, QA |
| R03 Lộ hồ sơ | Vừa / Cao | Tài liệu sai chủ hoặc dữ liệu thật trong log. Cô lập truy cập, xử lý sự cố và đánh giá nghĩa vụ thông báo. | Bảo mật |
| R04 Chi phí vượt dự toán | Cao / Cao | Chi nhanh hơn ngân sách theo ngày. Giảm phần ngữ cảnh, giữ quỹ trước, ngắt tác vụ mới sát trần. | Vận hành |
| R05 Sai tiếng Nhật | Vừa / Cao | Kính ngữ sai quan hệ hoặc thay đổi ý định. Duyệt mẫu bởi người đủ trình độ, khóa mẫu không đạt. | Nội dung |
| R06 Đọc sai CV | Cao / Vừa | Tệp nhiều cột, PDF ảnh, ngày sai. Đối chiếu cạnh nhau và chỉ nhập trường đã duyệt. | Phát triển |
| R07 Mất nguồn việc | Vừa / Cao | Thay điều khoản hoặc hết hạn. Tắt adapter, rút tin và cho dán JD riêng nếu có quyền. | Sản phẩm |
| R08 Lỗi nhà cung cấp | Vừa / Cao | Tỷ lệ timeout tăng. Ngắt mạch, thử giới hạn, giữ bản nháp và luồng thủ công. | Vận hành |
| R09 Dữ liệu bị phục hồi sai | Thấp / Cao | Quyền đã thu hồi xuất hiện sau restore. Cách ly phục hồi, áp sổ xóa và kiểm lại. | Dữ liệu |
| R10 Chỉ số gây hiểu lầm | Vừa / Cao | Người dùng hiểu điểm là xác suất đỗ. Ghi mẫu số, bằng chứng, tiêu chí và giới hạn ngay tại kết quả. | UX, QA |
| R11 Thị trường mới | Vừa / Cao | Chưa có căn cứ chuyển dữ liệu hoặc phân loại AI. Tạm đóng tính năng theo vùng cho đến khi thẩm định. | Sản phẩm |
| R12 Phụ thuộc cá nhân | Cao / Vừa | Chỉ một người biết cách khôi phục. Giữ runbook, cấu hình tái tạo và diễn tập định kỳ. | Vận hành |

<a id="pg137"></a>

## 22. Lộ trình phát triển

### Bốn giai đoạn phát triển

Ước lượng cho một người làm 30 giờ mỗi tuần, dựa trên các nhóm việc bên dưới. Thời gian chưa bao gồm chờ nhà cung cấp, ý kiến pháp lý, tìm người duyệt ngôn ngữ hoặc hỗ trợ người dùng sau phát hành.

| Giai đoạn và công sức | Giá trị và lựa chọn kỹ thuật | Phụ thuộc, rủi ro và điều kiện hoàn tất |
|---|---|---|
| GĐ1 / MVP / P0 — 420–540 giờ — 14–18 tuần | 33 FR. Chạy trọn luồng chuẩn bị hồ sơ VI/JA, AI có dẫn chứng, phỏng vấn chữ, thư, tracking cơ bản. React, Spring Boot, PostgreSQL, storage riêng, worker dùng DB, Docker và CI. | Cần mẫu song ngữ, bộ dữ liệu thử và quyết định nơi xử lý. Rủi ro phạm vi lớn và rò CV. Hoàn tất khi mọi P0, NFR GĐ1, khôi phục và điều kiện thử thật đạt. |
| GĐ2 / Production Ready / P1 — 300–420 giờ — 10–14 tuần | 19 FR mới. Quản trị, nội dung Nhật nâng cao, nhiệm vụ, mô phỏng công việc, phản hồi, lịch và nhắc. Worker riêng, CI/CD, monitoring và phục hồi theo thời điểm. | Phụ thuộc phản hồi thử nghiệm, hợp đồng dịch vụ và người duyệt JA. Rủi ro trực vận hành quá tải. Đạt tải S1, diễn tập rollback, đối soát chi phí và có lịch hỗ trợ. |
| GĐ3 / Scale-up / P1 — 180–300 giờ — 6–10 tuần | 5 FR mới. Giọng nói và nguồn tin được cấp phép. Đo nhu cầu Redis, RabbitMQ, cân bằng tải và worker co giãn. Tách tiến trình trước khi tách dịch vụ. | Cần quyền dùng nguồn, đồng ý âm thanh và số đo tải. Rủi ro chi phí, sự kiện lặp. Qua S2, không tính phí trùng, ẩn tin hết quyền và đạt điều kiện âm thanh. |
| GĐ4 / Global Expansion / P2 — 240–420 giờ — 8–14 tuần | 2 FR chia sẻ cố vấn, thẩm định thương mại hóa và một thị trường bổ sung. Cờ tính năng theo vùng, catalog, chính sách dữ liệu, hỗ trợ và gói thử. | Cần rà soát bản địa, hợp đồng và bằng chứng nhu cầu. Rủi ro quyền chia sẻ và chi phí hỗ trợ. Chỉ mở khi thẩm định từng vùng, kiểm quyền và đơn vị kinh tế đạt. |

Nếu triển khai tuần tự đủ bốn giai đoạn, tổng sơ bộ là 1.140–1.680 giờ, tương đương 38–56 tuần. GĐ3 và GĐ4 là lựa chọn đầu tư khi có tín hiệu nhu cầu. Việc thu tiền thực tế và hệ thống thanh toán cần ước lượng bổ sung theo thị trường.

> **Thứ tự ưu tiên**  
> P0 phải hoàn thành trước mở thử nghiệm bằng hồ sơ thật. P1 được triển khai theo nhu cầu và điều kiện vận hành. P2 cần bằng chứng lợi ích cao hơn chi phí và rủi ro còn lại.

<a id="pg138"></a>

### Kế hoạch xây MVP và mốc tám tuần

| Nhóm việc | Giờ | Phụ thuộc và bằng chứng hoàn thành |
|---|---|---|
| A. Nền tảng | 40–50 | Tạo repo, Compose, schema, OpenAPI, i18n, CI và dữ liệu giả. Chạy cùng một cấu hình trên máy mới. |
| B. Danh tính và dữ liệu | 65–80 | Sau A. Đăng ký, xác minh, phiên, phạm vi AI và quyền dữ liệu. Kiểm chủ thể chéo. |
| C. Hồ sơ và nhập tệp | 60–80 | Sau B. Mục tiêu, dữ kiện, cách ly PDF/DOCX, duyệt và lưu phiên bản. |
| D. JD, CV và xuất | 70–90 | Sau C. Nhập JD, xác nhận yêu cầu, so sánh bản và PDF VI/JA đúng phông. |
| E. Lõi AI và tư vấn | 65–85 | Sau B và C. Job, hạn mức, nguồn, schema, reviewer, duyệt và bộ kiểm định trước mở. |
| F. Luyện và theo dõi | 65–85 | Sau D và E. Phỏng vấn chữ, email nháp, đơn và dashboard. Kiểm lại toàn hành trình. |
| G. Kiểm định và phát hành | 55–70 | Sau các nhóm trước. Hoàn thiện kiểm thử đã viết trong từng nhóm, diễn tập phục hồi, đánh giá dữ liệu và vận hành thử. |

#### Mốc trình diễn riêng nếu chỉ có tám tuần

| Tuần | Kết quả có thể trình diễn sau mỗi hai tuần |
|---|---|
| 1–2 | Chạy ứng dụng và PostgreSQL cục bộ, có hai tài khoản thử, giao diện VI/JA, bốn trường mục tiêu và một dự án nhập tay. |
| 3–4 | Dán JD mẫu, duyệt yêu cầu, đối chiếu dữ kiện, tạo CV một mẫu và xuất PDF. Viết test tách chủ tài liệu. |
| 5–6 | Tạo worker nhận tác vụ, provider giả, kiểm schema, hiển thị nguồn và duyệt một đoạn 自己PR. Thử trên dữ liệu tổng hợp nếu có AI được phép. |
| 7–8 | Luyện 3 câu Backend bằng JA, xem nhận xét VI, lưu một đơn, thêm smoke test và trình diễn đường lui khi AI ngừng. |

Ở mốc này còn thiếu hoàn thiện nhập tệp, phục hồi tài khoản, kiểm thử đa thiết bị, rà soát pháp lý, bộ đánh giá AI đầy đủ và nhiều biến thể nghiệp vụ. Không mở cho hồ sơ thật chỉ vì demo đã chạy.

<a id="pg139"></a>

## 23. Ma trận truy vết yêu cầu

### Cách truy vết và quản lý thay đổi

Một dòng chức năng nối mục tiêu BIZ đến yêu cầu FR, ca sử dụng UC, API chính và hai cặp tiêu chí AC với ca kiểm thử TC. Các API phụ liên kết qua mã FR trong hợp đồng và tệp truy vết.

#### Ví dụ thay đổi quy tắc duyệt CV

Khi cho phép sửa bản gợi ý trước khi nhận, bắt đầu với FR-CV-006. Kiểm tra BR-007, BR-008, BR-030 và BR-033, luồng UC-009 và POST /reviews/{id}/decisions. Thay đổi chỉ được ghi vào phiên bản mới khi nguồn, quyền và phiên bản hiện tại vẫn đúng.

| Phạm vi | Điểm kiểm soát | Bằng chứng khi bàn giao |
|---|---|---|
| BIZ → FR | 10 mục tiêu phải có ít nhất một yêu cầu. Mỗi FR có ưu tiên và mốc phát hành. | Quét mã thiếu, trùng và liên kết ngược trong traceability.json. |
| FR → UC → API | 59 FR có UC và thao tác chính. 30 thao tác phụ dùng x-requirement để tìm FR gốc. | Đối chiếu đường dẫn, actor, điều kiện trước và mã lỗi với OpenAPI. |
| FR → AC → TC | Mỗi FR có hai cặp mã, ghép theo cùng thứ tự. 118 cặp độc lập. | Given là dữ liệu chuẩn bị, When là hành động, Then là kết quả phải kiểm. |
| NFR → TC | 36 yêu cầu chất lượng có tải, cách đo và mã TC riêng. | Đọc bảng chương 10. Mỗi TC kèm quy mô và kết quả kỳ vọng trong bộ kiểm thử. |
| BR → kiểm thử | Quy tắc trên phiếu và quy tắc chung áp dụng đồng thời. Không cần lặp toàn bộ quy tắc nền trên từng phiếu. | Rà các FR liên quan trước khi đổi quyền, nguồn, hạn mức hoặc quy tắc lưu dữ liệu. |

> **Cách đọc mã**  
> AC-001 và AC-002 đi với TC-001 và TC-002 tương ứng. Trong bảng rút gọn, mỗi dòng ghi đầy đủ hai cặp. Chọn một mã FR để mở ngay mô tả và tiêu chí nghiệm thu.

<a id="pg140"></a>

### Truy vết yêu cầu 01–15

| Mục tiêu | Yêu cầu | Use case | API chính | Tiêu chí ↔ ca kiểm thử |
|---|---|---|---|---|
| BIZ-01 | [FR-AUTH-001](#FR-AUTH-001) | [UC-001](#UC-001) | [API-001](#API-001) | [AC-001](#AC-001) ↔ TC-001 / [AC-002](#AC-002) ↔ TC-002 |
| BIZ-01 | [FR-AUTH-002](#FR-AUTH-002) | [UC-001](#UC-001) | [API-002](#API-002) | [AC-003](#AC-003) ↔ TC-003 / [AC-004](#AC-004) ↔ TC-004 |
| BIZ-01 | [FR-AUTH-003](#FR-AUTH-003) | [UC-002](#UC-002) | [API-003](#API-003) | [AC-005](#AC-005) ↔ TC-005 / [AC-006](#AC-006) ↔ TC-006 |
| BIZ-01 | [FR-AUTH-004](#FR-AUTH-004) | [UC-002](#UC-002) | [API-004](#API-004) | [AC-007](#AC-007) ↔ TC-007 / [AC-008](#AC-008) ↔ TC-008 |
| BIZ-01 | [FR-AUTH-005](#FR-AUTH-005) | [UC-002](#UC-002) | [API-005](#API-005) | [AC-009](#AC-009) ↔ TC-009 / [AC-010](#AC-010) ↔ TC-010 |
| BIZ-01 | [FR-AUTH-006](#FR-AUTH-006) | [UC-001](#UC-001) | [API-006](#API-006) | [AC-011](#AC-011) ↔ TC-011 / [AC-012](#AC-012) ↔ TC-012 |
| BIZ-01 | [FR-AUTH-007](#FR-AUTH-007) | [UC-001](#UC-001) | [API-007](#API-007) | [AC-013](#AC-013) ↔ TC-013 / [AC-014](#AC-014) ↔ TC-014 |
| BIZ-01 | [FR-DATA-001](#FR-DATA-001) | [UC-003](#UC-003) | [API-008](#API-008) | [AC-015](#AC-015) ↔ TC-015 / [AC-016](#AC-016) ↔ TC-016 |
| BIZ-01 | [FR-DATA-002](#FR-DATA-002) | [UC-003](#UC-003) | [API-009](#API-009) | [AC-017](#AC-017) ↔ TC-017 / [AC-018](#AC-018) ↔ TC-018 |
| BIZ-02 | [FR-LANG-001](#FR-LANG-001) | [UC-004](#UC-004) | [API-010](#API-010) | [AC-019](#AC-019) ↔ TC-019 / [AC-020](#AC-020) ↔ TC-020 |
| BIZ-03 | [FR-PRO-001](#FR-PRO-001) | [UC-005](#UC-005) | [API-011](#API-011) | [AC-021](#AC-021) ↔ TC-021 / [AC-022](#AC-022) ↔ TC-022 |
| BIZ-03 | [FR-PRO-002](#FR-PRO-002) | [UC-005](#UC-005) | [API-012](#API-012) | [AC-023](#AC-023) ↔ TC-023 / [AC-024](#AC-024) ↔ TC-024 |
| BIZ-03 | [FR-AI-001](#FR-AI-001) | [UC-006](#UC-006) | [API-013](#API-013) | [AC-025](#AC-025) ↔ TC-025 / [AC-026](#AC-026) ↔ TC-026 |
| BIZ-03 | [FR-AI-002](#FR-AI-002) | [UC-006](#UC-006) | [API-014](#API-014) | [AC-027](#AC-027) ↔ TC-027 / [AC-028](#AC-028) ↔ TC-028 |
| BIZ-10 | [FR-AI-003](#FR-AI-003) | [UC-006](#UC-006) | [API-015](#API-015) | [AC-029](#AC-029) ↔ TC-029 / [AC-030](#AC-030) ↔ TC-030 |

API chính là điểm vào đại diện. Tra mục x-requirement trong OpenAPI hoặc trường supportingApis trong ma trận dữ liệu để tìm các hành động bổ trợ.

<a id="pg141"></a>

### Truy vết yêu cầu 16–30

| Mục tiêu | Yêu cầu | Use case | API chính | Tiêu chí ↔ ca kiểm thử |
|---|---|---|---|---|
| BIZ-01 | [FR-AI-004](#FR-AI-004) | [UC-006](#UC-006) | [API-016](#API-016) | [AC-031](#AC-031) ↔ TC-031 / [AC-032](#AC-032) ↔ TC-032 |
| BIZ-04 | [FR-CV-001](#FR-CV-001) | [UC-007](#UC-007) | [API-017](#API-017) | [AC-033](#AC-033) ↔ TC-033 / [AC-034](#AC-034) ↔ TC-034 |
| BIZ-03 | [FR-CV-002](#FR-CV-002) | [UC-007](#UC-007) | [API-018](#API-018) | [AC-035](#AC-035) ↔ TC-035 / [AC-036](#AC-036) ↔ TC-036 |
| BIZ-04 | [FR-CV-003](#FR-CV-003) | [UC-008](#UC-008) | [API-019](#API-019) | [AC-037](#AC-037) ↔ TC-037 / [AC-038](#AC-038) ↔ TC-038 |
| BIZ-04 | [FR-CV-004](#FR-CV-004) | [UC-008](#UC-008) | [API-020](#API-020) | [AC-039](#AC-039) ↔ TC-039 / [AC-040](#AC-040) ↔ TC-040 |
| BIZ-04 | [FR-CV-005](#FR-CV-005) | [UC-009](#UC-009) | [API-021](#API-021) | [AC-041](#AC-041) ↔ TC-041 / [AC-042](#AC-042) ↔ TC-042 |
| BIZ-04 | [FR-CV-006](#FR-CV-006) | [UC-009](#UC-009) | [API-022](#API-022) | [AC-043](#AC-043) ↔ TC-043 / [AC-044](#AC-044) ↔ TC-044 |
| BIZ-04 | [FR-CV-007](#FR-CV-007) | [UC-008](#UC-008) | [API-023](#API-023) | [AC-045](#AC-045) ↔ TC-045 / [AC-046](#AC-046) ↔ TC-046 |
| BIZ-04 | [FR-CV-008](#FR-CV-008) | [UC-009](#UC-009) | [API-024](#API-024) | [AC-047](#AC-047) ↔ TC-047 / [AC-048](#AC-048) ↔ TC-048 |
| BIZ-04 | [FR-JD-001](#FR-JD-001) | [UC-010](#UC-010) | [API-025](#API-025) | [AC-049](#AC-049) ↔ TC-049 / [AC-050](#AC-050) ↔ TC-050 |
| BIZ-04 | [FR-JD-002](#FR-JD-002) | [UC-010](#UC-010) | [API-026](#API-026) | [AC-051](#AC-051) ↔ TC-051 / [AC-052](#AC-052) ↔ TC-052 |
| BIZ-05 | [FR-INT-001](#FR-INT-001) | [UC-011](#UC-011) | [API-027](#API-027) | [AC-053](#AC-053) ↔ TC-053 / [AC-054](#AC-054) ↔ TC-054 |
| BIZ-05 | [FR-INT-002](#FR-INT-002) | [UC-011](#UC-011) | [API-028](#API-028) | [AC-055](#AC-055) ↔ TC-055 / [AC-056](#AC-056) ↔ TC-056 |
| BIZ-05 | [FR-INT-003](#FR-INT-003) | [UC-012](#UC-012) | [API-029](#API-029) | [AC-057](#AC-057) ↔ TC-057 / [AC-058](#AC-058) ↔ TC-058 |
| BIZ-05 | [FR-INT-004](#FR-INT-004) | [UC-012](#UC-012) | [API-030](#API-030) | [AC-059](#AC-059) ↔ TC-059 / [AC-060](#AC-060) ↔ TC-060 |

API chính là điểm vào đại diện. Tra mục x-requirement trong OpenAPI hoặc trường supportingApis trong ma trận dữ liệu để tìm các hành động bổ trợ.

<a id="pg142"></a>

### Truy vết yêu cầu 31–45

| Mục tiêu | Yêu cầu | Use case | API chính | Tiêu chí ↔ ca kiểm thử |
|---|---|---|---|---|
| BIZ-06 | [FR-MAIL-001](#FR-MAIL-001) | [UC-013](#UC-013) | [API-031](#API-031) | [AC-061](#AC-061) ↔ TC-061 / [AC-062](#AC-062) ↔ TC-062 |
| BIZ-06 | [FR-MAIL-002](#FR-MAIL-002) | [UC-013](#UC-013) | [API-032](#API-032) | [AC-063](#AC-063) ↔ TC-063 / [AC-064](#AC-064) ↔ TC-064 |
| BIZ-08 | [FR-GAP-001](#FR-GAP-001) | [UC-014](#UC-014) | [API-033](#API-033) | [AC-065](#AC-065) ↔ TC-065 / [AC-066](#AC-066) ↔ TC-066 |
| BIZ-08 | [FR-GAP-002](#FR-GAP-002) | [UC-014](#UC-014) | [API-034](#API-034) | [AC-067](#AC-067) ↔ TC-067 / [AC-068](#AC-068) ↔ TC-068 |
| BIZ-05 | [FR-SIM-001](#FR-SIM-001) | [UC-015](#UC-015) | [API-035](#API-035) | [AC-069](#AC-069) ↔ TC-069 / [AC-070](#AC-070) ↔ TC-070 |
| BIZ-05 | [FR-SIM-002](#FR-SIM-002) | [UC-015](#UC-015) | [API-036](#API-036) | [AC-071](#AC-071) ↔ TC-071 / [AC-072](#AC-072) ↔ TC-072 |
| BIZ-07 | [FR-APP-001](#FR-APP-001) | [UC-016](#UC-016) | [API-037](#API-037) | [AC-073](#AC-073) ↔ TC-073 / [AC-074](#AC-074) ↔ TC-074 |
| BIZ-07 | [FR-APP-002](#FR-APP-002) | [UC-016](#UC-016) | [API-038](#API-038) | [AC-075](#AC-075) ↔ TC-075 / [AC-076](#AC-076) ↔ TC-076 |
| BIZ-07 | [FR-APP-003](#FR-APP-003) | [UC-016](#UC-016) | [API-039](#API-039) | [AC-077](#AC-077) ↔ TC-077 / [AC-078](#AC-078) ↔ TC-078 |
| BIZ-07 | [FR-APP-004](#FR-APP-004) | [UC-016](#UC-016) | [API-040](#API-040) | [AC-079](#AC-079) ↔ TC-079 / [AC-080](#AC-080) ↔ TC-080 |
| BIZ-09 | [FR-GIT-001](#FR-GIT-001) | [UC-017](#UC-017) | [API-041](#API-041) | [AC-081](#AC-081) ↔ TC-081 / [AC-082](#AC-082) ↔ TC-082 |
| BIZ-08 | [FR-DASH-001](#FR-DASH-001) | [UC-018](#UC-018) | [API-042](#API-042) | [AC-083](#AC-083) ↔ TC-083 / [AC-084](#AC-084) ↔ TC-084 |
| BIZ-08 | [FR-DASH-002](#FR-DASH-002) | [UC-018](#UC-018) | [API-043](#API-043) | [AC-085](#AC-085) ↔ TC-085 / [AC-086](#AC-086) ↔ TC-086 |
| BIZ-09 | [FR-JOB-001](#FR-JOB-001) | [UC-019](#UC-019) | [API-044](#API-044) | [AC-087](#AC-087) ↔ TC-087 / [AC-088](#AC-088) ↔ TC-088 |
| BIZ-09 | [FR-JOB-002](#FR-JOB-002) | [UC-019](#UC-019) | [API-045](#API-045) | [AC-089](#AC-089) ↔ TC-089 / [AC-090](#AC-090) ↔ TC-090 |

API chính là điểm vào đại diện. Tra mục x-requirement trong OpenAPI hoặc trường supportingApis trong ma trận dữ liệu để tìm các hành động bổ trợ.

<a id="pg143"></a>

### Truy vết yêu cầu 46–59

| Mục tiêu | Yêu cầu | Use case | API chính | Tiêu chí ↔ ca kiểm thử |
|---|---|---|---|---|
| BIZ-09 | [FR-JOB-003](#FR-JOB-003) | [UC-019](#UC-019) | [API-046](#API-046) | [AC-091](#AC-091) ↔ TC-091 / [AC-092](#AC-092) ↔ TC-092 |
| BIZ-09 | [FR-JOB-004](#FR-JOB-004) | [UC-019](#UC-019) | [API-047](#API-047) | [AC-093](#AC-093) ↔ TC-093 / [AC-094](#AC-094) ↔ TC-094 |
| BIZ-07 | [FR-NTF-001](#FR-NTF-001) | [UC-020](#UC-020) | [API-048](#API-048) | [AC-095](#AC-095) ↔ TC-095 / [AC-096](#AC-096) ↔ TC-096 |
| BIZ-07 | [FR-NTF-002](#FR-NTF-002) | [UC-020](#UC-020) | [API-049](#API-049) | [AC-097](#AC-097) ↔ TC-097 / [AC-098](#AC-098) ↔ TC-098 |
| BIZ-10 | [FR-ADM-001](#FR-ADM-001) | [UC-021](#UC-021) | [API-050](#API-050) | [AC-099](#AC-099) ↔ TC-099 / [AC-100](#AC-100) ↔ TC-100 |
| BIZ-10 | [FR-ADM-002](#FR-ADM-002) | [UC-021](#UC-021) | [API-051](#API-051) | [AC-101](#AC-101) ↔ TC-101 / [AC-102](#AC-102) ↔ TC-102 |
| BIZ-10 | [FR-ADM-003](#FR-ADM-003) | [UC-022](#UC-022) | [API-052](#API-052) | [AC-103](#AC-103) ↔ TC-103 / [AC-104](#AC-104) ↔ TC-104 |
| BIZ-10 | [FR-ADM-004](#FR-ADM-004) | [UC-022](#UC-022) | [API-053](#API-053) | [AC-105](#AC-105) ↔ TC-105 / [AC-106](#AC-106) ↔ TC-106 |
| BIZ-10 | [FR-ADM-005](#FR-ADM-005) | [UC-021](#UC-021) | [API-054](#API-054) | [AC-107](#AC-107) ↔ TC-107 / [AC-108](#AC-108) ↔ TC-108 |
| BIZ-10 | [FR-OPS-001](#FR-OPS-001) | [UC-023](#UC-023) | [API-055](#API-055) | [AC-109](#AC-109) ↔ TC-109 / [AC-110](#AC-110) ↔ TC-110 |
| BIZ-10 | [FR-OPS-002](#FR-OPS-002) | [UC-023](#UC-023) | [API-056](#API-056) | [AC-111](#AC-111) ↔ TC-111 / [AC-112](#AC-112) ↔ TC-112 |
| BIZ-10 | [FR-OPS-003](#FR-OPS-003) | [UC-023](#UC-023) | [API-057](#API-057) | [AC-113](#AC-113) ↔ TC-113 / [AC-114](#AC-114) ↔ TC-114 |
| BIZ-08 | [FR-SHR-001](#FR-SHR-001) | [UC-024](#UC-024) | [API-058](#API-058) | [AC-115](#AC-115) ↔ TC-115 / [AC-116](#AC-116) ↔ TC-116 |
| BIZ-08 | [FR-SHR-002](#FR-SHR-002) | [UC-024](#UC-024) | [API-059](#API-059) | [AC-117](#AC-117) ↔ TC-117 / [AC-118](#AC-118) ↔ TC-118 |

API chính là điểm vào đại diện. Tra mục x-requirement trong OpenAPI hoặc trường supportingApis trong ma trận dữ liệu để tìm các hành động bổ trợ.

<a id="pg144"></a>

## 24. Phát triển và thương mại hóa

### Mô hình thương mại và giới hạn đầu tư

Kiểm chứng trước liệu ứng viên có quay lại sau khi đã tạo CV. Nhu cầu có thể tập trung vào vài tuần trước đợt tuyển, vì vậy cần thử cả gói theo lượt và gói theo tháng.

| Đề xuất | Giá trị và giả thuyết | Chi phí, độ khó và điều kiện |
|---|---|---|
| Gói miễn phí | Lập hồ sơ, xuất dữ liệu, theo dõi thủ công và một số lượt AI. Giảm rào cản để tự đánh giá chất lượng. | Thấp, GĐ1 thử hạn mức, GĐ4 chốt quyền lợi. Theo dõi chi phí mỗi người kích hoạt và tỷ lệ lạm dụng. |
| Gói luyện theo lượt | Ứng viên sắp phỏng vấn có thể cần nhiều lượt trong thời gian ngắn. Hiển thị số lượt còn lại và quy tắc hoàn lượt. | Vừa, GĐ4 sau khảo sát sẵn sàng trả tiền. Thiết kế sổ quyền lợi, đối soát và chính sách hoàn trước khi thu. |
| Premium tháng | Hạn mức cao hơn và báo cáo theo thời gian. Không mua quyền truy cập dữ liệu hoặc điểm số cao hơn. | Cao, GĐ4. Cần thanh toán, thuế, hủy gói, hỗ trợ và sự đồng ý rõ. Những phần này chưa thuộc hợp đồng API hiện tại. |
| Cố vấn | Nhận phản hồi của người thật về đúng phần đã chia sẻ. Bản chụp hạn chế rủi ro lộ dữ liệu. | Cao, GĐ4. Kiểm danh tính, thu hồi, báo cáo lạm dụng và trách nhiệm hỗ trợ trước khi mở. |
| Thị trường mới | Tận dụng catalog dịch có sẵn, bổ sung văn phong, mẫu tài liệu và quy tắc địa phương. | Cao, GĐ4. Mở từng vùng sau thẩm định dữ liệu, người rà soát ngôn ngữ, hỗ trợ và nhu cầu thực. |

#### Ví dụ quyết định tài chính nội bộ

Giả định thu ròng 5 USD/người/tháng, chi AI 1,20 USD, hạ tầng biến đổi 0,50 USD và hỗ trợ 0,80 USD. Phần đóng góp còn 2,50 USD. Nếu chi cố định là 100 USD/tháng, điểm hòa vốn vận hành giản lược là 40 người trả phí. Nếu AI tăng lên 2,40 USD thì cần 77 người.

Đây là phép thử độ nhạy, chưa gồm công phát triển, thuế hoặc chi phí thu hút người dùng. Thay bằng giá thực và phân bố sử dụng p50/p95 trước khi định giá. Không bán dữ liệu hồ sơ cho bên tuyển dụng.

<a id="pg145"></a>

### Đề xuất cải tiến và quyết định còn mở

| Cải tiến | Lợi ích nghiệp vụ | Khả thi, độ khó và giai đoạn |
|---|---|---|
| Nguồn theo từng dữ kiện | Phát hiện nhầm vai trò, trạng thái chứng chỉ và số liệu. Dùng lại trong nhiều tác vụ. | Vừa, GĐ1. Dùng mã trường và locator, không cần vector. Đo tỷ lệ nhận định có bằng chứng. |
| Thông báo kết quả cũ | Ngăn áp dụng nhận xét đã lỗi thời sau khi đổi mục tiêu hoặc JD. | Thấp, GĐ1. So versionId và đánh dấu STALE. Đo số ghi đè sai bản. |
| Bản nháp và tiếp tục | Giảm mất dữ liệu khi mạng chậm hoặc chuyển giao diện trong lúc nhập tiếng Nhật. | Vừa, GĐ1. Lưu trạng thái trên bộ nhớ khi đổi UI, đồng bộ bản nháp riêng có phiên bản khi có máy chủ. Không lưu CV rõ trong localStorage. |
| Gắn cờ nhận định sai | Tạo đường phản hồi cho lỗi chất lượng, giúp chọn ca hồi quy mà không thu toàn bộ hồ sơ. | Vừa, GĐ2. Cho chia sẻ đúng trích đoạn. Đo thời gian xử lý và lỗi lặp. |
| OCR cho bản quét | Giảm nhập lại khi CV không có lớp văn bản. | Cao, xem xét GĐ3 nếu trên 15% của 100 lượt nhập là bản ảnh. Kiểm chi phí, định dạng Nhật và quyền xử lý trước khi làm. |

#### Các quyết định có người chịu trách nhiệm

- **OD-01 Trước beta**　Chủ sản phẩm xác nhận vùng lưu trữ, provider, điều khoản dữ liệu, bảng giá, trần và thời hạn xử lý quyền. Chỉ mở adapter đã được duyệt.
- **OD-02 Trước phát hành**　Người rà soát tiếng Nhật xác nhận mẫu, rubric và bộ ca. Người vận hành báo cáo tải, khôi phục và lịch trực có thể đáp ứng.
- **OD-03 Trước mở nguồn**　Chủ sản phẩm kiểm chứng quyền nhập, lưu, hiển thị tin, cấp lại dữ liệu và trách nhiệm gỡ. Nếu thiếu bằng chứng thì giữ nhập JD cá nhân.
- **OD-04 Trước thu tiền**　Xác nhận thị trường thí điểm, thuế và hoàn tiền, hỗ trợ người mua, đơn vị kinh tế và hợp đồng thanh toán. Tạo yêu cầu mới có truy vết trước khi viết chức năng thu tiền.

<a id="pg146"></a>

## 25. Thuật ngữ, phụ lục và nguồn tham khảo

### Thuật ngữ và cách sử dụng bộ tài liệu

| Thuật ngữ | Nghĩa trong sản phẩm |
|---|---|
| JD / CV | Job Description mô tả vị trí cần tuyển. CV trình bày năng lực do ứng viên xác nhận. |
| 履歴書 / 職務経歴書 | Hồ sơ thông tin và quá trình học tập, công việc / tài liệu mô tả chi tiết kinh nghiệm làm việc. |
| 自己PR / 志望動機 / 自己紹介 | Trình bày điểm mạnh / động lực ứng tuyển / giới thiệu bản thân. |
| 報告・連絡・相談 | Báo cáo, liên lạc và trao đổi xin ý kiến trong môi trường làm việc. |
| BrSE / IT Communicator | Kỹ sư cầu nối / người hỗ trợ giao tiếp giữa các bên trong dự án IT. |
| RBAC / ACL | Phân quyền theo vai trò / danh sách quyền trên tài nguyên cụ thể. |
| JWT / MFA / CSRF | Token ký xác thực / xác thực nhiều yếu tố / giả mạo yêu cầu giữa các trang. |
| PII / DPIA | Thông tin nhận dạng cá nhân / đánh giá tác động bảo vệ dữ liệu theo ngữ cảnh GDPR. |
| RAG / embedding | Tạo phản hồi dựa trên dữ liệu truy xuất / biểu diễn vector cho tìm kiếm tương đồng. |
| STT / TTS | Chuyển lời nói thành văn bản / đọc văn bản thành tiếng nói. |
| Snapshot / rubric | Bản chụp có phiên bản / bộ tiêu chí và thang đánh giá có mô tả. |
| Idempotency / outbox | Giữ một hiệu ứng cho yêu cầu lặp / lưu sự kiện cùng giao dịch để xử lý sau. |
| SLO / p95 | Mục tiêu chất lượng dịch vụ / phân vị 95 của các kết quả đo. |
| RPO / RTO | Khoảng dữ liệu tối đa chấp nhận mất / thời gian mục tiêu để khôi phục. |

#### Tệp đồng hành

Bản HTML tự chứa có tìm kiếm theo mã, tiêu đề hoặc nội dung. Gói kỹ thuật gồm bản Markdown, 13 sơ đồ SVG, danh mục yêu cầu, ma trận truy vết, ca kiểm thử JSON, đề xuất OpenAPI và cặp schema, ví dụ phản hồi CV. Các tệp sử dụng cùng bộ mã với bản PDF.

<a id="pg147"></a>

### Kỹ thuật yêu cầu và an toàn ứng dụng

Chọn tên tài liệu để mở nguồn. Các mục tiêu tải, ngân sách, thời gian phát triển và chính sách mặc định là phương án của dự án. Các nguồn dưới đây hỗ trợ diễn giải tiêu chuẩn, nghĩa vụ và biện pháp kiểm soát.

<a id="S1"></a>

**S1**　[ISO/IEC/IEEE 29148:2018](https://www.iso.org/standard/72089.html)  
ISO. Phạm vi và quy trình kỹ thuật yêu cầu.

<a id="S2"></a>

**S2**　[OpenAPI Specification 3.1.0](https://spec.openapis.org/oas/v3.1.0.html)  
OpenAPI Initiative. Cấu trúc operation, schema và security scheme.

<a id="S3"></a>

**S3**　[WCAG 2.2](https://www.w3.org/TR/WCAG22/)  
W3C. Tiêu chí bàn phím, tương phản, ngôn ngữ và thông báo trạng thái.

<a id="S4"></a>

**S4**　[Application Security Verification Standard](https://asvs.owasp.org/)  
OWASP. Căn cứ lập danh sách kiểm soát bảo mật ứng dụng.

<a id="S5"></a>

**S5**　[File Upload Cheat Sheet](https://cheatsheetseries.owasp.org/cheatsheets/File_Upload_Cheat_Sheet.html)  
OWASP. Kiểm tra tệp, cách ly, giới hạn dung lượng và bảo vệ kho lưu trữ.

<a id="S6"></a>

**S6**　[LLM Prompt Injection Prevention](https://cheatsheetseries.owasp.org/cheatsheets/LLM_Prompt_Injection_Prevention_Cheat_Sheet.html)  
OWASP. Phân tách chỉ dẫn với dữ liệu và kiểm soát đầu ra.

<a id="S7"></a>

**S7**　[RFC 9700, mục 4.14](https://www.rfc-editor.org/rfc/rfc9700.html#section-4.14)  
IETF. Nguyên tắc bảo vệ và xoay refresh token. Dùng tham khảo cho luồng phiên.

#### Cơ sở phạm vi

Đề bài dự án IT Japanese Career Assistant do chủ sản phẩm cung cấp là cơ sở cho 15 nhóm nghiệp vụ, yêu cầu song ngữ, giới hạn sử dụng AI và bốn giai đoạn. Quy tắc đánh số, ưu tiên, mốc tải và thiết kế lưu trữ là phương án đề xuất trong phiên bản này.

<a id="pg148"></a>

### Nguồn pháp lý và hướng dẫn theo thị trường

Chọn tên tài liệu để mở nguồn. Các mục tiêu tải, ngân sách, thời gian phát triển và chính sách mặc định là phương án của dự án. Các nguồn dưới đây hỗ trợ diễn giải tiêu chuẩn, nghĩa vụ và biện pháp kiểm soát.

<a id="S8"></a>

**S8**　[Luật Bảo vệ dữ liệu cá nhân 91/2025/QH15](https://datafiles.chinhphu.vn/cpp/files/vbpq/2025/7/91qh.signed.pdf)  
Quốc hội Việt Nam. Đọc đặc biệt Điều 20–23 về đánh giá tác động và thông báo vi phạm.

<a id="S9"></a>

**S9**　[Nghị định 356/2025/NĐ-CP](https://vanban.chinhphu.vn/?docid=216387&pageid=27160)  
Chính phủ Việt Nam. Quy định chi tiết và biện pháp thi hành Luật Bảo vệ dữ liệu cá nhân.

<a id="S10"></a>

**S10**　[Nghị định 392/2026/NĐ-CP](https://congbaocdn.chinhphu.vn/180507251028987904/2026/10/30/470847-1793260356_v1_1793322377_signed.pdf)  
Công báo số 566. Chương VII, Điều 43–45 và điều khoản thi hành, chuyển tiếp.

<a id="S11"></a>

**S11**　[Luật Trí tuệ nhân tạo 134/2025/QH15](https://vanban.chinhphu.vn/?docid=216334&pageid=27160&typegroupid=3)  
Quốc hội Việt Nam. Căn cứ đánh giá phân loại rủi ro và nghĩa vụ minh bạch.

<a id="S12"></a>

**S12**　[Nghị định 142/2026/NĐ-CP](https://media.chinhphu.vn/ban-hanh-nghi-dinh-quy-dinh-chi-tiet-mot-so-dieu-va-bien-phap-thi-hanh-luat-tri-tue-nhan-tao-102260508162952667.htm)  
Cổng Thông tin điện tử Chính phủ. Giới thiệu văn bản hướng dẫn Luật Trí tuệ nhân tạo và nguyên tắc phân loại.

<a id="S13"></a>

**S13**　[APPI, hướng dẫn chung của PPC](https://www.ppc.go.jp/personalinfo/legal/guidelines_tsusoku/)  
Ủy ban Bảo vệ thông tin cá nhân Nhật Bản. Mục đích, an toàn, kiểm soát bên xử lý và quyền cá nhân.

<a id="S14"></a>

**S14**　[APPI, chuyển cho bên thứ ba ở nước ngoài](https://www.ppc.go.jp/personalinfo/legal/guidelines_offshore/)  
PPC Nhật Bản. Hướng dẫn chuyên đề về Điều 28, thông tin cần cung cấp và theo dõi biện pháp tương đương.

<a id="S15"></a>

**S15**　[APPI, ứng phó sự cố lộ dữ liệu](https://www.ppc.go.jp/personalinfo/legal/leakAction/)  
PPC Nhật Bản. Loại sự cố, báo cáo ban đầu, báo cáo chính thức và thông báo cá nhân.

<a id="S16"></a>

**S16**　[Regulation (EU) 2016/679](https://eur-lex.europa.eu/eli/reg/2016/679/oj/eng)  
EUR-Lex. GDPR, Điều 3, 5–6, 9, 12–22, 25, 28, 32–35 và Chương V.

<a id="S17"></a>

**S17**　[Regulation (EU) 2024/1689](https://eur-lex.europa.eu/eli/reg/2024/1689/oj/eng)  
EUR-Lex. AI Act, Điều 6, 50, 113 và Phụ lục III về các trường hợp sử dụng cần xem xét.

Phải rà lại tình trạng hiệu lực, văn bản sửa đổi, điều khoản chuyển tiếp và hướng dẫn địa phương trước mỗi lần mở thị trường hoặc thay đổi mục đích xử lý.
