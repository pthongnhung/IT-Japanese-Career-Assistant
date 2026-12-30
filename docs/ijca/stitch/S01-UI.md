# Sprint S1 · Thiết kế giao diện Xác thực, Phiên & Quyền dữ liệu AI (`S01-UI`)

## 1. Tham chiếu Google Stitch MCP

- **Project:** `IT Japanese Career Assistant` (`7417728964813785770`)
- **Design System:** `IJCA Pine Teal & Warm Stone` (`assets/14990303654192124401`)

| Màn hình | Screen ID | Thiết bị | Ngôn ngữ mẫu | Route React |
|---|---|---|---|---|
| `S01-Auth-Desktop-VI` | `ef75e7245ae14a789ac3ecdfc6326ef5` | Desktop (`2560×2048`) | `vi` | `/login`, `/register`, `/verify-email`, `/forgot-password`, `/reset-password` |
| `S01-Sessions-Consent-Desktop-VI` | `f4d68581203544ce9ba2bd333639f4d7` | Desktop (`2560×2130`) | `vi` | `/settings/sessions`, `/settings/privacy` |
| `S01-Auth-Consent-Mobile-JA` | `98acffcbc1de4b5d9f08ecafd7469f8a` | Mobile (`780×1896`) | `ja` | Responsive `360px`–`430px` |

## 2. Nguyên tắc triển khai UI/UX & Bảo mật Frontend

1. **Không lưu token vào `localStorage`/`sessionStorage`:** `AccessJWT` và `csrfToken` giữ trong bộ nhớ RAM (`AuthContext.jsx`); `IJCA_REFRESH` là cookie `HttpOnly; SameSite=Strict` (+ `Secure` theo môi trường).
2. **Single-Flight Refresh Lock (`httpClient.js`):** nhiều request đồng thời nhận `401` chỉ gửi đúng 1 `POST /api/v1/sessions/refresh` kèm `X-CSRF-Token` và `credentials: 'include'`.
3. **Fail-Closed `FR-DATA-001` (`DataConsentPage.jsx`):** mọi checkbox nguồn dữ liệu mặc định bỏ chọn (`[]`), hiển thị badge trạng thái đóng mặc định và lịch sử thay đổi bất biến.
4. **Song ngữ động (`vi`/`ja`):** mọi banner lưu trạng thái có cấu trúc `{ type, key }` để dịch tức thời khi đổi `uiLang` mà không mất bản nháp đang nhập.
5. **Lazy Loading (`React.lazy`):** toàn bộ route S1 và T005–T010 tải tách chunk, đưa main bundle Vite xuống `< 330 kB` (không còn cảnh báo `> 500 kB`).
