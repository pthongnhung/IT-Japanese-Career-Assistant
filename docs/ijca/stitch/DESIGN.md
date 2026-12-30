# IT Japanese Career Assistant (IJCA) · Design System & Stitch Reference

Tài liệu quy chuẩn thiết kế chính thức của dự án **IT Japanese Career Assistant** (đã được duyệt tại **T003B**). Mọi task giao diện sau này (`T004+`) bắt buộc đọc tài liệu này và tái sử dụng đúng Project Stitch, Design System **Pine Teal & Warm Stone** và các nguyên tắc UI/UX dưới đây.

---

## 1. Tham chiếu Google Stitch

| Thuộc tính | Giá trị thực tế |
|---|---|
| **Tên dự án Stitch** | `IT Japanese Career Assistant` |
| **Stitch Project ID** | `7417728964813785770` (`projects/7417728964813785770`) |
| **Đường dẫn Project Stitch** | https://stitch.withgoogle.com/projects/7417728964813785770 |
| **Quyền truy cập** | `PRIVATE` (`RESTRICTED`) |
| **Design System ID** | `14990303654192124401` (`assets/14990303654192124401`) |
| **Tên Design System** | `IJCA Pine Teal & Warm Stone Minimalist Design System` |

### Màn hình đã duyệt & lịch sử tham chiếu trên Stitch (T003B – T010)

| Task | Tên màn hình | Screen ID | Thiết bị | Ngôn ngữ | Trạng thái |
|---|---|---|---|---|---|
| **T003B (Chính thức Desktop)** | `T003-System-Check-Laptop-Minimal` | `b696de555d1842088b05b1c1a003505e` | Desktop tối ưu laptop 15.6" (`max-w: 1120px`) | Tiếng Việt (`vi`) | ✅ **Đã duyệt & Triển khai** |
| **T003B (Chính thức Mobile)** | `T003-System-Check-Mobile` | `6afbb687d0c04386921c4c1aced32664` | Mobile (`390 × 884px`, retina `780 × 1768px`) | Tiếng Nhật (`ja`) | ✅ **Đã duyệt & Nghiệm thu** |
| **T004B (Chính thức Desktop)** | `T004-Preferences-Desktop-VI` | `34fe4e439a0a44239c4d07aa5dbc800c` | Desktop Modal căn giữa (`~500px`, tối ưu laptop 15.6") | Tiếng Việt (`vi`) | ✅ **Đã duyệt, Tinh chỉnh & Triển khai (T004C)** |
| **T004B (Chính thức Mobile)** | `T004-Preferences-Mobile-JA` | `76172f7e1d834171b1a0b4c10211cbd0` | Mobile Bottom Sheet (`390 × 844px`, bo góc trên `20px`) | Tiếng Nhật (`ja`) | ✅ **Đã duyệt, Tinh chỉnh & Triển khai (T004C)** |
| **T005B (Bước 1 Desktop)** | `T005-CareerTarget-Form-Desktop-VI` | `d2a6fabdacb84eb5be606bac80207f1d` | Desktop (`1366 × 650px`, xuất `2560 × 2048px`) | Tiếng Việt (`vi`) | ✅ **Đã duyệt & Triển khai (T005C)** |
| **T005B (Bước 2 Desktop)** | `T005-CareerTarget-Review-Desktop-VI` | `e9c660cb9d56457c96d0e506030a1a4c` | Desktop (`1366 × 650px`, xuất `2560 × 2048px`) | Tiếng Việt (`vi`) | ✅ **Đã duyệt & Triển khai (T005C)** |
| **T005B (Bước 1 Mobile)** | `T005-CareerTarget-Form-Mobile-JA` | `6bb8d27d47ae426194dd22396ee28a44` | Mobile (`390 × 844px`, xuất `780 × 2230px`) | Tiếng Nhật (`ja`) | ✅ **Đã duyệt & Triển khai (T005C)** |
| **T005B (Bước 2 Mobile)** | `T005-CareerTarget-Review-Mobile-JA` | `e6c404df7e864db0a7231c200ac14e7b` | Mobile (`390 × 844px`, xuất `780 × 1794px`) | Tiếng Nhật (`ja`) | ✅ **Đã duyệt & Triển khai (T005C)** |
| **T006 (Desktop)** | `T006-Profile-Projects-Desktop-VI` | `260cb6d8e09444f9be55d8777cf5a6e3` | Desktop (`1366 × 650px`, xuất `2560 × 2062px`) | Tiếng Việt (`vi`) | ✅ **Đã duyệt & Triển khai (T006)** |
| **T006 (Mobile)** | `T006-Profile-Projects-Mobile-JA` | `863b7569ea954f0c819351c60dbd7c9c` | Mobile (`390 × 844px`, xuất `780 × 2216px`) | Tiếng Nhật (`ja`) | ✅ **Đã duyệt & Triển khai (T006)** |
| **T007 (Desktop)** | `T007-JD-Extraction-Desktop-VI` | `829a0d89703c47d7bbfe5bc150ab8e96` | Desktop (`1366 × 650px`, xuất `2560 × 2048px`) | Tiếng Việt (`vi`) | ✅ **Đã duyệt & Triển khai (T007)** |
| **T007 (Mobile)** | `T007-JD-Extraction-Mobile-JA` | `99f1b398a66b4f22b9714fd552e56f1f` | Mobile (`390 × 844px`, xuất `780 × 3014px`) | Tiếng Nhật (`ja`) | ✅ **Đã duyệt & Triển khai (T007)** |
| **T008 (Desktop)** | `T008-JD-Review-Desktop-VI` | `24a779b090244a1697771588f5deca69` | Desktop (`1366 × 650px`, xuất `2560 × 2048px`) | Tiếng Việt (`vi`) | ✅ **Đã duyệt & Triển khai (T008)** |
| **T008 (Mobile)** | `T008-JD-Review-Mobile-JA` | `127e5125ada0411a9793e0374b36ae09` | Mobile (`390 × 844px`, xuất `780 × 2576px`) | Tiếng Nhật (`ja`) | ✅ **Đã duyệt & Triển khai (T008)** |
| **T009 (Desktop)** | `T009-JD-Match-Desktop-VI` | `73c1cff8010b40828c844279171e0c61` | Desktop (`1366 × 650px`, xuất `2560 × 2114px`) | Tiếng Việt (`vi`) | ✅ **Đã thiết kế & Triển khai (T009)** |
| **T009 (Mobile)** | `T009-JD-Match-Mobile-JA` | `a48f946d44494c81ab2e45b166466e76` | Mobile (`390 × 844px`, xuất `780 × 2984px`) | Tiếng Nhật (`ja`) | ✅ **Đã thiết kế & Triển khai (T009)** |
| **T010 (Desktop)** | `T010-CV-Builder-Desktop-VI` | `2cb95800192b4851a151ad782dbe7367` | Desktop (`1366 × 650px`, xuất `2560 × 2294px`) | Tiếng Việt (`vi`) | ✅ **Đã thiết kế & Triển khai (T010)** |
| **T010 (Mobile)** | `T010-CV-Builder-Mobile-JA` | `0d220bfde8364943b5003b558bd17a1e` | Mobile (`390 × 844px`, xuất `780 × 3258px`) | Tiếng Nhật (`ja`) | ✅ **Đã thiết kế & Triển khai (T010)** |
| **S01 (Desktop Auth)** | `S01-Auth-Desktop-VI` | `ef75e7245ae14a789ac3ecdfc6326ef5` | Desktop (`1366 × 650px`, xuất `2560 × 2048px`) | Tiếng Việt (`vi`) | ✅ **Đã thiết kế & Triển khai (Sprint S1)** |
| **S01 (Desktop Sessions & Consent)** | `S01-Sessions-Consent-Desktop-VI` | `f4d68581203544ce9ba2bd333639f4d7` | Desktop (`1366 × 650px`, xuất `2560 × 2130px`) | Tiếng Việt (`vi`) | ✅ **Đã thiết kế & Triển khai (Sprint S1)** |
| **S01 (Mobile Auth & Consent)** | `S01-Auth-Consent-Mobile-JA` | `98acffcbc1de4b5d9f08ecafd7469f8a` | Mobile (`390 × 844px`, xuất `780 × 1896px`) | Tiếng Nhật (`ja`) | ✅ **Đã thiết kế & Triển khai (Sprint S1)** |
| T003B (Tham khảo PA A) | `T003-Option-A-Minimalist-Technical` | `e21aec7003804f4397ca121fe000f667` | Desktop (`1440px`) | Tiếng Việt (`vi`) | Tham khảo (gốc trước khi tối ưu 1 màn hình) |
| T003B (Tham khảo PA B) | `T003-Option-B-Visual-Connection-Flow` | `07c8c15976c44805ab7beb642d2686f7` | Desktop (`1440px`) | Tiếng Việt (`vi`) | Tham khảo |

---

## 2. Định hướng thẩm mỹ & Nguyên tắc thiết kế

- **Phong cách:** Modern Minimalist, Premium SaaS, **Japanese Minimalism**, Calm & Professional, Clean & Elegant, Soft Neutral Colors, Human-centered Design, Accessible (**WCAG 2.2 AA**).
- **Trải nghiệm sử dụng lâu:** Dịu mắt trên màn hình laptop 15.6" FHD (ưu tiên nền đá ấm `#F2F3EF` & giấy sáng dịu `#FAFBF8` thay vì trắng chói `#FFFFFF` diện tích lớn), phân cấp rõ ràng, không rối mắt.
- **Loại bỏ tuyệt đối:** Hero Banner lớn, sidebar không cần thiết, hình minh họa/clipart lớn, hiệu ứng 3D, gradient rực rỡ, màu neon/phát sáng, glassmorphism nặng, biểu đồ/số liệu thừa.

---

## 3. Color Palette chính thức (Pine Teal & Warm Stone)

| Nhóm | Token | Mã màu | Vai trò |
|---|---|---|---|
| **Brand** | `primary` | `#285C57` | Logo `IJCA`, nút chính (Primary CTA), chữ/điểm nhấn active |
| | `primary-hover` | `#204A46` | Trạng thái hover/active của nút chính |
| | `secondary` | `#6B9188` | Trạng thái đang tải, điểm nhấn phụ dịu |
| | `accent` | `#C6A66B` | Điểm nhấn vàng đồng tiết chế |
| **Surfaces** | `background` | `#F2F3EF` | Nền trang chính (Warm Soft Stone) |
| | `surface` | `#FAFBF8` | Header, card, panel trạng thái, accordion |
| | `secondary-surface` | `#E8EFEB` | Thanh trạng thái tổng, pill ngôn ngữ đang chọn |
| **Text & Border** | `heading` | `#203432` | Tiêu đề trang, tiêu đề mục, tên thành phần |
| | `body` | `#526763` | Nội dung mô tả, nhãn phụ, mốc thời gian |
| | `border` | `#DCE3DF` | Đường phân cách mảnh `1px`, viền panel |
| **Semantic** | `success` | `#287052` | Trạng thái `Đã kết nối` / `接続済み` *(kèm icon dấu tích)* |
| | `warning` | `#92601D` | Trạng thái `Suy giảm` / `一部障害` *(kèm icon cảnh báo)* |
| | `error` | `#B34F4F` | Trạng thái `Không thể kết nối` / `接続できません` *(kèm icon lỗi)* |

> **Quy tắc WCAG 2.2 AA:** Không bao giờ dùng màu sắc làm dấu hiệu duy nhất; mọi trạng thái đều kết hợp **biểu tượng + nhãn chữ rõ ràng**.

---

## 4. Typography & Kích thước thành phần

- **Tiếng Việt & Latin:** `Be Vietnam Pro`
- **Tiếng Nhật:** `Noto Sans JP`
- **Dữ liệu kỹ thuật / JSON / URL:** `IBM Plex Mono`

| Thành phần | Quy chuẩn |
|---|---|
| Max content width | `1120px` (căn giữa, responsive linh hoạt cho `1280×620`, `1366×650`, `1536×730`, `1920×1080` và Mobile `390px`) |
| Header height | `64px` trên Tablet/Desktop (`sm:h-16`), `56px` trên Mobile (`h-14`). Nút chuyển ngôn ngữ dùng `VI` / `日本語` trên Mobile (vùng chạm `>= 44×44px`) và `Tiếng Việt` / `日本語` trên `sm:`+; tên sản phẩm không cắt dấu `...`. |
| Page heading | `26–28px`, SemiBold (`600`), `#203432` |
| Section heading | `18–20px`, SemiBold (`600`), `#203432` |
| Body text | `14–16px`, Regular (`400`), `#526763` |
| Caption / Mono | `13–14px` |
| Button height | `44px` tối thiểu trên Mobile (full-width), `42px` trên Desktop (`sm:w-auto`), radius `10px` |
| Panel / Card radius | `12px`, padding `16–20px`, gap `16–20px`, border `1px solid #DCE3DF` |
| Chống tràn ngang | **Cấm dùng `overflow-x: hidden`** trên `html`/`body` để che lỗi bố cục; xử lý `min-w-0`, `break-words` (`[overflow-wrap:anywhere]`, không dùng `break-all`) và cuộn ngang nội bộ trên vùng `<pre>` JSON. |

---

## 5. Quy chuẩn Song ngữ Việt – Nhật (SRS Chương 12)

- Chỉ hiển thị **1 ngôn ngữ giao diện (`uiLang`) tại một thời điểm** (`vi` hoặc `ja`), trừ nút chuyển đổi `Tiếng Việt` / `日本語`.
- Giữ riêng `uiLang`, `taskLang`, `feedbackLang` theo SRS Chương 12 (T003B chuyển đổi tại chỗ `uiLang`; T004 lưu cấu hình & múi giờ).
- Không dịch tên trường hoặc giá trị gốc trong JSON phản hồi API; định dạng thời gian theo locale `vi-VN` / `ja-JP`.
