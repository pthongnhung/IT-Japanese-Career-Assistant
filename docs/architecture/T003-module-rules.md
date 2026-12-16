# T003A · Quy tắc Kiến trúc Modular Monolith & ArchUnit

**Dự án:** IT Japanese Career Assistant (IJCA)  
**Tham chiếu:** SRS Chương 15 (Kiến trúc hệ thống), `NFR-MAINT-001`, `TC-143`.  
**Test tự động:** `backend/src/test/java/com/ijca/architecture/ModularMonolithArchitectureTest.java`.

---

## 1. Tám miền nghiệp vụ được bảo vệ

Tất cả 8 module nằm dưới `com.ijca.modules.*` đều được kiểm tra tự động trong mọi lần chạy `.\mvnw.cmd test` và trên CI:

1. `identity` — Tài khoản, tùy chọn ngôn ngữ/múi giờ, phiên và phân quyền.
2. `career` — Mục tiêu ứng tuyển, phiên bản hồ sơ bất biến, dự án, dữ kiện.
3. `documents` — CV, phiên bản CV, xuất PDF/DOCX, mẫu Nhật.
4. `opportunities` — Phân tích JD, đối chiếu, việc làm, theo dõi đơn ứng tuyển.
5. `practice` — Phỏng vấn mô phỏng, giao tiếp công việc IT.
6. `assistant` — Trợ lý AI có dẫn chứng, tác vụ nền, prompt.
7. `notifications` — Thư nháp, nhắc lịch, hộp thông báo.
8. `operations` — Dashboard, hạn mức, audit, quản trị.

---

## 2. Cấu trúc phân lớp trong mỗi module & Quy tắc phụ thuộc

```text
com.ijca.modules.<module>/
├── api/             # Giao diện công khai & DTO để module khác gọi (và REST Controller sau này)
├── application/     # Application Service điều phối use case (@Transactional)
├── domain/          # Entity, Enum, Value Object, quy tắc nghiệp vụ thuần
└── infrastructure/  # Spring Data JPA Repository, Adapter kỹ thuật nội bộ
```

### 7 quy tắc ArchUnit bắt buộc

| # | Tên test trong `ModularMonolithArchitectureTest` | Quy tắc được thực thi |
|---|---|---|
| 1 | `modulesShouldBeFreeOfCyclicDependencies` | **0 vòng phụ thuộc** giữa 8 module nghiệp vụ (`NFR-MAINT-001`, `TC-143`). |
| 2 | `modulesShouldNotAccessInternalPackagesOrRepositoriesOfOtherModules` | Module A **tuyệt đối không** truy cập `domain`, `application`, hoặc `infrastructure` (bao gồm `*Repository`) của module B; chỉ giao tiếp qua `com.ijca.modules.<B>.api..`. |
| 3 | `sharedPackageShouldNotAccessModuleInternalInfrastructureOrApplication` | Tầng `com.ijca.shared..` (như `DemoCandidateSeeder`) chỉ được gọi module nghiệp vụ qua package `.api` công khai. |
| 4 | `controllersShouldNotAccessRepositoriesDirectly` | Không `@RestController` / `@Controller` nào được phụ thuộc trực tiếp Spring Data `Repository` hay `modules.*.infrastructure..`. |
| 5 | `domainLayerShouldNotDependOnApiApplicationOrInfrastructure` | Tầng `domain` giữ độc lập, không phụ thuộc `api`, `application` hay `infrastructure`. |
| 6 | `infrastructureLayerShouldNotDependOnApiOrApplication` | Tầng `infrastructure` không phụ thuộc ngược lên `api` hoặc `application`. |
| 7 | `repositoriesShouldResideOnlyInModuleInfrastructurePackages` | Mọi Spring Data `Repository` phải đặt đúng trong `modules.*.infrastructure..`. |

---

## 3. Ví dụ đúng và sai khi giao tiếp giữa hai module

- **ĐÚNG (`career` → `identity`):** `CandidateProfileQueryService` (trong `career.application`) chỉ gọi interface `com.ijca.modules.identity.api.IdentityAccountQuery` và nhận DTO `AccountIdentityView`.
- **SAI (bị ArchUnit chặn build ngay lập tức):** Một class trong `career.application` inject trực tiếp `com.ijca.modules.identity.infrastructure.AccountRepository`.

---

## 4. Cách chạy Architecture Test trên Windows PowerShell

```powershell
cd D:\IT_Japanese_Career_Assistant\backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
.\mvnw.cmd test "-Dtest=ModularMonolithArchitectureTest"
```

---

## 5. Rà soát an toàn dữ liệu T002 (Ghi nhận kỹ thuật)

- **Tính bất biến của phiên bản cũ:**
  - `profile_version`: Đã được bảo vệ ở **cả 2 tầng** — JPA (`updatable = false` cho mọi cột nội dung) và PostgreSQL trigger `trg_profile_version_immutable` (chỉ cho phép đổi `is_current`).
  - `profile_project` và `profile_fact`: Đã khóa sửa ở tầng JPA (`updatable = false`, không có setter), **chưa có** `BEFORE UPDATE` / `BEFORE DELETE` trigger ở tầng PostgreSQL trong `V1`. Không sửa `V1` đã áp dụng; sẽ cân nhắc bổ sung trigger append-only trong migration kế tiếp (ví dụ khi làm luồng chỉnh sửa hồ sơ ở T006).
- **`password_hash` dạng `{disabled}`:** Là giá trị tạm khóa đăng nhập dành riêng cho 2 tài khoản demo T002. Khi triển khai **T027** (đăng ký) phải dùng Argon2id/BCrypt, và khi triển khai **T029** (đăng nhập/Spring Security) bắt buộc từ chối đăng nhập (`401`) với mọi tài khoản có prefix `{disabled}`.

---

## 6. Lỗi thường gặp & Cách xử lý

- **`Architecture Violation ... was violated`:** Kiểm tra dòng báo lỗi chỉ rõ class gọi và class bị cấm; đưa phương thức cần chia sẻ vào interface trong `modules.<target>.api` rồi gọi qua interface đó thay vì import thẳng Repository nội bộ.
- **Lưu ý PowerShell khi dùng `-Dtest=...`:** Luôn đặt tham số trong ngoặc kép `"-Dtest=ModularMonolithArchitectureTest"` để PowerShell không tách dấu chấm.
