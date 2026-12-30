# Sprint S1 · Đặc tả API Xác thực, Phiên, MFA Quản trị & Quyền dữ liệu AI

Tham chiếu chuẩn: `docs/ijca/srs/SRS.md`, `docs/ijca/srs/openapi.yaml` (`API-001`–`API-008`, `AUX-001`, `AUX-002`, `AUX-003`, `AUX-030`).

## 1. Danh sách Endpoint triển khai (`app.api.auth.enabled=true`)

| API ID | Method & Path | Bảo mật | Mã trạng thái chính | Quy tắc nghiệp vụ |
|---|---|---|---|---|
| `API-001` | `POST /api/v1/accounts` | Public + `Idempotency-Key` | `202`, `409`, `422`, `429` | Không tiết lộ email tồn tại (`TC-001`/`TC-002`), mật khẩu `12–128` ký tự BCrypt, `additionalProperties: false` |
| `AUX-001` | `POST /api/v1/verifications/resend` | Public + `Idempotency-Key` | `202`, `422`, `429` | Giới hạn tối đa `3` lần / `15` phút theo IP và email đã băm |
| `API-002` | `POST /api/v1/verifications` | Public + `Idempotency-Key` | `200`, `410`, `422` | Mã một lần hạn `30` phút, tiêu thụ nguyên tử (`consumeAtomically`), không cấp JWT (`TC-003`/`TC-004`) |
| `API-003` | `POST /api/v1/sessions` | Public + `Idempotency-Key` | `200`, `401`, `403`, `422`, `429` | `AccessJWT` `600s` (`HS256`, `iss`, `aud`, `sub`, `sid`, `role`), `IJCA_REFRESH` `HttpOnly; SameSite=Strict`, Admin bắt buộc TOTP `6` chữ số một lần (`TC-005`/`TC-006`) |
| `AUX-002` | `GET /api/v1/sessions` | `AccessJWT` | `200`, `401` | Chỉ trả phiên đang hoạt động của chính chủ |
| `API-004` | `POST /api/v1/sessions/refresh` | `IJCA_REFRESH` Cookie + `X-CSRF-Token` + `Origin` | `200`, `401`, `403` | Xoay vòng Refresh Token, giữ hạn tuyệt đối `30` ngày, dùng lại token cũ thu hồi cả họ phiên (`family_id`, `TC-007`/`TC-008`) |
| `API-005` | `DELETE /api/v1/sessions/{id}` | `AccessJWT` + `Idempotency-Key` | `204`, `401`, `404`, `409` | `id` = UUID phiên hoặc `all`; phiên người khác trả `404` (`BR-004`, `TC-009`/`TC-010`) |
| `API-006` | `POST /api/v1/password-resets` | Public + `Idempotency-Key` | `202`, `422`, `429` | Phản hồi đồng nhất cho email tồn tại và không tồn tại (`TC-011`/`TC-012`) |
| `API-007` | `POST /api/v1/password-resets/confirm` | Public + `Idempotency-Key` | `204`, `410`, `422` | Hạn `15` phút, cấm trùng mật khẩu cũ (`422`), đổi thành công thu hồi toàn bộ phiên (`TC-013`/`TC-014`) |
| `API-008` | `PUT /api/v1/me/grants/{id}` | `AccessJWT` + `Idempotency-Key` | `200`, `401`, `404`, `409`, `422` | `sources` `1..8` UUID duy nhất, `decision` `GRANT`/`REVOKE`, ghi lịch sử bất biến (`TC-015`/`TC-016`) |
| `AUX-003` | `GET /api/v1/me/grants` | `AccessJWT` | `200`, `401` | Trả danh sách quyền hiện tại và toàn bộ `history` của chính chủ |
| `AUX-030` | `DELETE /api/v1/me/grants/{id}` | `AccessJWT` + `Idempotency-Key` | `204`, `401`, `404`, `409` | Rút toàn bộ quyền ngay lập tức, giữ nhật ký kiểm toán |

## 2. Kết nối liên module sạch ArchUnit (7/7 PASS)

- `com.ijca.shared.security.JwtAuthenticationFilter` → `com.ijca.modules.identity.api.AuthSessionValidationPort`
- `com.ijca.modules.opportunities.application.DefaultJdContentPermissionPort` → `com.ijca.modules.identity.api.DataGrantQueryPort`
- `com.ijca.shared.security.SecurityContextAccountProvider` triển khai `CurrentAccountProvider` theo nguyên tắc **fail-closed**.
