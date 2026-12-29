# DEPENDENCIES · Ma trận Phụ thuộc 8 Module & Cổng Giao tiếp (`.api`)

Mọi phụ thuộc liên module bắt buộc đi qua package `.api` công khai và được bảo vệ tự động bởi `ModularMonolithArchitectureTest` (`7/7` luật ArchUnit).

---

## 1. Bản đồ 8 module nghiệp vụ (SRS Chương 15)

| Module | Vai trò chính | Trạng thái mã | Cổng `.api` công khai hiện có | Module phụ thuộc vào |
|---|---|---|---|---|
| `identity` | Tài khoản, xác thực JWT, phiên, quyền dữ liệu (`FR-DATA-001`), tùy chọn VI/JA & múi giờ, Idempotency 24h | Đang dùng (`24` file; mở rộng lớn ở **S1**) | `IdentityAccountQuery`, `IdempotencyPort`, `PreferenceUseCase` *(S1 thêm `DataConsentPort`)* | `shared` |
| `career` | Mục tiêu ứng tuyển (`FR-PRO-001`), hồ sơ & dự án/chứng chỉ có phiên bản (`FR-PRO-002`) | Đang dùng (`51` file) | `CareerTargetPersonalizationGate`, `CareerMatchEvidencePort`, `CareerTargetUseCase`, `ProfileUseCase` | `shared`, `identity.api` |
| `opportunities` | Trích xuất/duyệt/đối chiếu JD (`FR-JD-001..002`), đơn ứng tuyển (`FR-APP-001..004`), tin tuyển dụng (`FR-JOB-*`) | Đang dùng (`42` file; mở rộng **S5**) | `JdVersionReadPort`, `JobDescriptionUseCase`, `JdContentPermissionPort` *(SPI chờ `identity` cài đặt ở S1)* | `shared`, `identity.api`, `career.api` |
| `documents` | Tạo/quản lý nhiều CV (`FR-CV-003`), phiên bản/diff (`FR-CV-004`), xuất PDF (`FR-CV-007`), rà soát CV (`FR-CV-005..006`) | Đang dùng (`19` file; mở rộng **S3–S4**) | `CvUseCase` *(S2 thêm read port cho `dashboard`/S5 `practice`)* | `shared`, `identity.api`, `career.api`, `opportunities.api` |
| `assistant` | Context Builder (`FR-AI-001`), hàng đợi `ai_job` PostgreSQL & hủy tác vụ (`FR-AI-003..004`), quản lý prompt/chi phí AI | Giữ chỗ (`1` file; dựng ở **S4**) | Dự kiến S4: `AiJobPort`, `AiContextPort` | `shared`, `identity.api`, `operations.api` |
| `practice` | Phỏng vấn mô phỏng (`FR-INT-001..004`), mô phỏng giao tiếp (`FR-SIM-001..002`), soạn email (`FR-MAIL-*`) | Giữ chỗ (`1` file; dựng ở **S5**) | Dự kiến S5: `InterviewSummaryPort` | `shared`, `identity.api`, `career.api`, `documents.api`, `opportunities.api`, `assistant.api` |
| `notifications` | Kênh & lịch nhắc (`FR-NTF-001..002`), outbox phát 1 lần | Giữ chỗ (`1` file; GĐ2) | — | `shared`, `identity.api` |
| `operations` | Dự toán/chi phí AI (`FR-OPS-001..003`), kiểm toán quản trị (`FR-ADM-*`), Dashboard tổng hợp | Giữ chỗ (`1` file; S2/S4) | Dự kiến S4: `AiBudgetPort` | `shared`, `identity.api` |

---

## 2. Thứ tự mở khóa phụ thuộc (Critical Path)

```mermaid
flowchart LR
  S1["S1: Spring Security + JWT\n+ FR-DATA-001 Consent"] --> S2["S2: App Shell + Dashboard\n+ Bật 5 API T004–T010"]
  S2 --> S3["S3: CV Versioning + PDF\n(API-020, API-023)"]
  S1 --> S4["S4: Shared ai_job Queue\n+ Budget + AI CV Review"]
  S3 --> S4
  S3 --> S5["S5: Mock Interview\n+ Applications"]
  S4 --> S5
  S5 --> S6["S6: Full-Journey E2E\n+ Hardening"]
```
