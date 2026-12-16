# T002 · Thiết kế Cơ sở dữ liệu (Database Design)

**Dự án:** IT Japanese Career Assistant (IJCA)  
**Phạm vi:** Task T002 — Lược đồ lõi `identity` & `career`, Flyway Migration, nạp 2 ứng viên mẫu tách biệt và kiểm thử trên PostgreSQL 16 thật.  
**Tham chiếu:** `docs/ijca/tasks/T002.md`, `docs/ijca/srs/SRS.md` (Ch. 9, 14, 15, 19), `docs/ijca/srs/openapi.yaml`, `docs/ijca/mau/ung-vien.json`.  
**Sơ đồ ERD:** Xem [T002-erd.md](T002-erd.md).

---

## 1. Tổng quan 6 bảng được tạo ở T002

| # | Bảng | Module | Vai trò chính |
|---|---|---|---|
| 1 | `account` | `identity` | Định danh tài khoản và mã chủ sở hữu (`id` = `ownerId` / `user_id`). |
| 2 | `preference` | `identity` | Tùy chọn ngôn ngữ song ngữ độc lập (`ui_lang`, `task_lang`, `feedback_lang`) và múi giờ IANA (`zone`). |
| 3 | `career_target` | `career` | Mục tiêu ứng tuyển 4 trường bắt buộc (`role_code`, `level`, `japanese_level`, `goal`), tối đa 1 bản `is_active = TRUE` trên mỗi chủ sở hữu. |
| 4 | `profile_version` | `career` | Phiên bản hồ sơ bất biến (`rev`, `parent_id`, `target_id`, `snapshot JSONB`), tối đa 1 bản `is_current = TRUE` trên mỗi chủ sở hữu. |
| 5 | `profile_project` | `career` | Dữ kiện dự án chuẩn hóa theo từng phiên bản hồ sơ (`confirmed` mặc định `FALSE`, `result` cho phép `NULL`). |
| 6 | `profile_fact` | `career` | Dữ kiện hồ sơ linh hoạt có nguồn gốc và trạng thái xác nhận (`JSONB`, `confirmed` mặc định `FALSE`). |

> **Phạm vi chưa tạo ở T002:** Chưa tạo các bảng xác thực phiên/JWT (`auth_session`, `one_time_token`, `role_binding`), CV/JD/AI/đơn ứng tuyển (`cv`, `jd_version`, `ai_job`, `application`, `outbox_event`...) để tránh thiết kế dư thừa trước các task tương ứng.

---

## 2. Chi tiết cấu trúc bảng, ràng buộc & Index

### 2.1 `account` (`identity`)
- **PK:** `id UUID DEFAULT gen_random_uuid()`
- **UNIQUE:** `uq_account_email_key (email_key)`
- **CHECK:**
  - `email_key` không rỗng, không khoảng trắng thừa và luôn viết thường (`email_key = LOWER(BTRIM(email_key))`) — theo `BR-001`.
  - `password_hash` là `NOT NULL` và không rỗng/khoảng trắng — theo SRS Ch. 14. *(Ở T002 chưa có đăng nhập; tài khoản mẫu dùng giá trị khóa đăng nhập `{disabled}demo-seed-non-loginable:<ownerId>`, không lưu mật khẩu plaintext).*
  - `status IN ('PENDING', 'ACTIVE', 'LOCKED', 'DELETED')`.

### 2.2 `preference` (`identity`)
- **PK:** `id UUID DEFAULT gen_random_uuid()`
- **FK:** `user_id` → `account(id)`
- **UNIQUE:** `uq_preference_user_id (user_id)` — đảm bảo quan hệ **1-1** với `account`.
- **CHECK:** `ui_lang`, `task_lang`, `feedback_lang IN ('vi', 'ja')`; `zone` không rỗng (`BR-015`); `rev > 0` (`BR-030`).

### 2.3 `career_target` (`career`)
- **PK:** `id UUID DEFAULT gen_random_uuid()`
- **FK:** `user_id` → `account(id)`
- **UNIQUE:**
  - `uq_career_target_user_rev (user_id, rev)`
  - `uq_career_target_id_user (id, user_id)` *(hỗ trợ Composite FK)*
- **Partial Unique Index:** `uq_career_target_active_user ON career_target(user_id) WHERE is_active = TRUE`
- **CHECK (khớp SRS `FR-PRO-001` & OpenAPI `API-011`):**
  - `role_code`: không rỗng, viết hoa chuẩn hóa (`role_code = UPPER(BTRIM(role_code))`).
  - `level IN ('INTERN', 'FRESHER', 'JUNIOR', 'MIDDLE', 'SENIOR')`.
  - `japanese_level IN ('NONE', 'N5', 'N4', 'N3', 'N2', 'N1')`.
  - `char_length(BTRIM(goal)) BETWEEN 5 AND 500`.
  - `rev > 0`.

### 2.4 `profile_version` (`career`)
- **PK:** `id UUID DEFAULT gen_random_uuid()`
- **FK:**
  - `user_id` → `account(id)`
  - **Composite FK:** `(target_id, user_id)` → `career_target(id, user_id)`
  - **Composite FK:** `(parent_id, user_id)` → `profile_version(id, user_id)`
- **UNIQUE:**
  - `uq_profile_version_user_rev (user_id, rev)`
  - `uq_profile_version_id_user (id, user_id)` *(hỗ trợ Composite FK)*
- **Partial Unique Index:** `uq_profile_version_current_user ON profile_version(user_id) WHERE is_current = TRUE`
- **Secondary Index:** `idx_profile_version_user_created ON profile_version(user_id, created_at DESC)`
- **CHECK & Trigger bất biến:**
  - `rev > 0`, `parent_id IS NULL OR parent_id <> id`, `jsonb_typeof(snapshot) = 'object'`.
  - Trigger `trg_profile_version_immutable` (BEFORE UPDATE) chặn sửa mọi cột nội dung (`user_id`, `rev`, `target_id`, `parent_id`, `snapshot`, `created_at`); chỉ cho phép cập nhật cờ `is_current`.

### 2.5 `profile_project` (`career`)
- **PK:** `id UUID DEFAULT gen_random_uuid()`
- **Composite FK:** `(profile_version_id, user_id)` → `profile_version(id, user_id)`
- **UNIQUE:** `uq_profile_project_version_key (profile_version_id, project_key)`
- **Secondary Index:** `idx_profile_project_user_version ON profile_project(user_id, profile_version_id)`
- **Giá trị mặc định & CHECK:**
  - `confirmed BOOLEAN NOT NULL DEFAULT FALSE` — chỉ chuyển `TRUE` khi chủ hồ sơ xác nhận rõ ràng (`BR-007`).
  - `result TEXT NULL` — giữ `NULL` khi chưa có số liệu/thành tích, không tự suy diễn.
  - `project_category VARCHAR(30) NULL` (`ACADEMIC | PERSONAL | TEAM`), `role_name VARCHAR(120) NULL` — không tự đoán từ dữ liệu mẫu.
  - `team_size >= 1`; `project_key`, `name`, `contribution` không rỗng; `evidence_url` (nếu có) phải bắt đầu bằng `https://` (`FR-PRO-002` & OpenAPI `API-012`).

### 2.6 `profile_fact` (`career`)
- **PK:** `id UUID DEFAULT gen_random_uuid()`
- **Composite FK:** `(profile_version_id, user_id)` → `profile_version(id, user_id)`
- **UNIQUE:** `uq_profile_fact_version_field_key (profile_version_id, field, fact_key)`
- **Secondary Index:** `idx_profile_fact_user_version_confirmed ON profile_fact(user_id, profile_version_id, confirmed)`
- **Giá trị mặc định & CHECK:** `confirmed DEFAULT FALSE`; `source_type IN ('SELF_DECLARED', 'IMPORTED_DOCUMENT', 'GITHUB', 'PROJECT')`; `field`, `fact_key`, `locator` không rỗng.

---

## 3. Phân tích quan hệ giữa các bảng

- **1 - 1:** `account` ↔ `preference` (mỗi tài khoản có đúng 1 cấu hình ngôn ngữ & múi giờ hiện hành).
- **1 - N:** `account` → `career_target`, `account` → `profile_version`, `career_target` → `profile_version` (tùy chọn), `profile_version` → `profile_version` (`parent_id`), `profile_version` → `profile_project`, `profile_version` → `profile_fact`.
- **N - N:** Chưa phát sinh trong phạm vi T002 (các bảng trung gian như `grant_source` hay `saved_job` thuộc các task sau).

---

## 4. Cơ chế quản lý phiên bản hồ sơ & Nguồn dữ liệu chính

1. **Append-Only Immutable Versioning (`BR-008`, `BR-030`):**
   - Mỗi lần lưu thay đổi hồ sơ sẽ tạo dòng `profile_version` mới (`rev + 1`, `parent_id` trỏ về bản cũ, `is_current = TRUE`) và hạ cờ `is_current = FALSE` ở bản cũ trong cùng một giao dịch `@Transactional`.
   - Nội dung bản cũ (`snapshot`, các `profile_project` và `profile_fact` gắn với `profile_version_id` cũ) **không bao giờ bị ghi đè**, giúp các phiên bản CV hoặc đơn ứng tuyển sau này tham chiếu đúng dữ liệu lịch sử (`BR-016`, `BR-033`).
2. **Nguồn dữ liệu chính (Source of Truth):**
   - `profile_project` và `profile_fact` là **nguồn dữ liệu chuẩn hóa chính** cho truy vấn theo chủ sở hữu, ràng buộc dữ liệu, trạng thái xác nhận (`confirmed`) và khóa tham chiếu (`project_id`).
   - `profile_version.snapshot` (JSONB) là **ảnh chụp bất biến phục vụ đọc/đối chiếu** được sinh đồng bộ từ `profile_project` và `profile_fact` tại thời điểm chốt phiên bản — không chỉnh sửa độc lập.

---

## 5. Cơ chế phân tách dữ liệu người dùng & ranh giới Module

1. **Tầng Database (Defense-in-Depth):** Mọi bảng dữ liệu cá nhân đều có `user_id NOT NULL` và dùng **Composite Foreign Key** `(target_id, user_id)`, `(parent_id, user_id)`, `(profile_version_id, user_id)`. PostgreSQL tự chặn mọi thao tác gắn nhầm dữ liệu giữa 2 tài khoản.
2. **Tầng Repository & Application Service:** Mọi truy vấn tài nguyên cá nhân đều bắt buộc nhận `ownerId` (ví dụ `findByIdAndUserId(projectId, ownerId)`). Không dùng `findById(projectId)` trần trong service nghiệp vụ.
3. **Ranh giới Modular Monolith (`identity` ↔ `career`):**
   - Module `career` **không** inject `AccountRepository` hay `PreferenceRepository` của module `identity`.
   - Giao tiếp liên module chỉ đi qua giao diện công khai `com.ijca.modules.identity.api.IdentityAccountQuery`.

---

## 6. Hướng dẫn chạy Flyway Migration & Nạp dữ liệu mẫu

### 6.1 Flyway Schema Migration (dùng chung mọi môi trường)
- File migration duy nhất ở T002: `backend/src/main/resources/db/migration/V1__init_identity_and_career_schema.sql`.
- Cấu hình trong `backend/src/main/resources/application.yml`:
  - `spring.flyway.locations: classpath:db/migration`
  - `spring.flyway.baseline-on-migrate: false`
  - `spring.jpa.hibernate.ddl-auto: validate`
- Khi Backend khởi động, Flyway tự động áp dụng `V1` lên PostgreSQL (`ijca_db`), sau đó Hibernate `validate` kiểm tra khớp toàn bộ Entity JPA với schema.

### 6.2 Nạp dữ liệu mẫu tách biệt khỏi Flyway Schema History
- **Không** dùng `V2` trong `flyway_schema_history` cho dữ liệu demo.
- Dữ liệu mẫu đọc từ `backend/src/main/resources/seed/ung-vien.json` (đồng bộ 1:1 với `docs/ijca/mau/ung-vien.json`) thông qua `com.ijca.shared.seed.DemoCandidateSeeder`.
- Seeder **chỉ kích hoạt** khi thỏa **đồng thời 2 điều kiện**:
  1. Active Spring profile là `local` hoặc `test`.
  2. `app.seed.demo.enabled=true` (mặc định trong `application.yml` là `false`, chỉ bật `true` trong `application-local.yml`).
- Chạy Backend ở chế độ local (có nạp 2 hồ sơ mẫu idempotent) trên Windows PowerShell:
  ```powershell
  cd backend
  $env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
  $env:SPRING_PROFILES_ACTIVE = "local"
  .\mvnw.cmd spring-boot:run
  ```

---

## 7. Các câu SQL tự kiểm tra dữ liệu trên PostgreSQL local

Chạy trực tiếp từ Windows PowerShell tại thư mục gốc dự án (`D:\IT_Japanese_Career_Assistant`):

### 7.1 Kiểm tra danh sách bảng và lịch sử Flyway
```powershell
docker exec ijca-postgres psql -U ijca_user -d ijca_db -c "\dt public.*"
docker exec ijca-postgres psql -U ijca_user -d ijca_db -c "SELECT installed_rank, version, description, script, success FROM flyway_schema_history ORDER BY installed_rank;"
```

### 7.2 Kiểm tra 2 ứng viên mẫu và tính tách biệt dữ liệu
```powershell
docker exec ijca-postgres psql -U ijca_user -d ijca_db -c "SELECT a.id AS owner_id, a.email_key, p.ui_lang, p.task_lang, p.feedback_lang, p.zone, ct.role_code, ct.level, ct.japanese_level, pr.name AS project_name, pr.team_size, pr.result, pr.confirmed FROM account a JOIN preference p ON p.user_id = a.id JOIN career_target ct ON ct.user_id = a.id AND ct.is_active = TRUE JOIN profile_version pv ON pv.user_id = a.id AND pv.is_current = TRUE JOIN profile_project pr ON pr.profile_version_id = pv.id AND pr.user_id = a.id ORDER BY a.email_key;"
```

### 7.3 Kiểm tra truy vấn dự án theo từng `ownerId` riêng biệt
```powershell
# Chỉ dự án của tài khoản A (Lịch mượn sách)
docker exec ijca-postgres psql -U ijca_user -d ijca_db -c "SELECT id, name, team_size, contribution, result, confirmed FROM profile_project WHERE user_id = '10000000-0000-4000-8000-000000000001';"

# Chỉ dự án của tài khoản B (Trình quản lý sự kiện)
docker exec ijca-postgres psql -U ijca_user -d ijca_db -c "SELECT id, name, team_size, contribution, result, confirmed FROM profile_project WHERE user_id = '10000000-0000-4000-8000-000000000002';"
```

### 7.4 Kiểm tra số lượng bản ghi sau khi khởi động lại (không trùng lặp)
```powershell
docker exec ijca-postgres psql -U ijca_user -d ijca_db -c "SELECT 'account' AS tbl, COUNT(*) FROM account UNION ALL SELECT 'preference', COUNT(*) FROM preference UNION ALL SELECT 'career_target', COUNT(*) FROM career_target UNION ALL SELECT 'profile_version', COUNT(*) FROM profile_version UNION ALL SELECT 'profile_project', COUNT(*) FROM profile_project UNION ALL SELECT 'profile_fact', COUNT(*) FROM profile_fact;"
```
