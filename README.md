# IT Japanese Career Assistant (IJCA)

Ứng dụng web song ngữ **Việt – Nhật** hỗ trợ ứng viên IT chuẩn bị hồ sơ ứng tuyển: đối chiếu mô tả công việc (JD), biên soạn & rà soát CV, luyện phỏng vấn, soạn thư tuyển dụng và theo dõi đơn ứng tuyển.

> **Trạng thái hiện tại:** Đã hoàn thành và tích hợp vào `develop`: **T001** (khởi tạo dự án & kết nối), **T002** (Database 6 bảng, Flyway `V1`, seed 2 ứng viên mẫu tách biệt), **T003A/B** (Springdoc OpenAPI 3.1, ArchUnit 8 module, CI, Design System **Pine Teal & Warm Stone** trên Stitch & React responsive), **T004** (Preferences API + Flyway `V2` `idempotency_record` + React song ngữ & IME `I18N-04`), **T005** (Career Target `API-011` + 4 màn hình Stitch + trang `/onboarding/target`), **T006** (Profile & Projects `AUX-006`/`API-012` + 2 màn hình Stitch + trang `/profile`), **T007** (JD Extraction `API-025`/`API-015` + Flyway `V3` + 2 màn hình Stitch + trang `/job-descriptions`), **T008** (JD Review & Immutable Version `AUX-013` + Flyway `V4` + 2 màn hình Stitch + duyệt từng dòng trên `/job-descriptions`), **T009** (JD Evidence Matching `API-026` + Flyway `V5` + 2 màn hình Stitch + khung đối chiếu trên `/job-descriptions`); và đang hoàn thiện **T010** trên nhánh `feature/T010-cv-builder` (Flyway `V6` `cv_template`/`cv`/`cv_version`, cổng đọc `opportunities.api` `JdVersionReadPort`, module `documents` với `API-019` `POST /api/v1/cvs`, `AUX-009` `GET /api/v1/cvs`, `AUX-026` `GET /api/v1/catalog`, lắp ráp chỉ dữ kiện đã xác nhận theo `BR-007`/`TC-023`/`TC-024`, sao chép độc lập `TC-037`, kiểm tra ngôn ngữ mẫu `TC-038` & mẫu ngừng phát hành `409 TEMPLATE_DEPRECATED`; Google Stitch Desktop `2cb95800192b4851a151ad782dbe7367` & Mobile `0d220bfde8364943b5003b558bd17a1e`; giao diện `/cvs` + chế độ xem thử DEV `/cvs?demo=1` chỉ dùng bộ nhớ, tắt hoàn toàn trên production `dist/`).
>
> **Giới hạn phụ thuộc T029 / FR-DATA-001 / dịch vụ `ai_job` dùng chung:** Các endpoint nghiệp vụ cần xác thực (`GET`/`PUT /api/v1/me/preferences`, `PUT /api/v1/me/target`, `GET`/`PUT /api/v1/me/profile`, `POST /api/v1/job-descriptions`, `GET /api/v1/jobs/{id}`, `PUT /api/v1/job-descriptions/{id}/requirements`, `POST /api/v1/job-descriptions/{id}/matches`, `POST`/`GET /api/v1/cvs`, `GET /api/v1/catalog`) hiện đang tắt cờ mặc định ở Backend (`app.api.*.enabled=false`) và sẽ được nối trực tiếp khi triển khai lớp JWT Authentication ở **T029**. Riêng T007–T009, cổng xác nhận quyền sử dụng nội dung `JdContentPermissionPort` mặc định fail-closed (`false` → `403`) cho tới khi triển khai `FR-DATA-001`, và `GET /api/v1/jobs/{id}` sẽ hợp nhất sang dịch vụ `ai_job` dùng chung. Toàn bộ nghiệp vụ Backend và kiểm thử tích hợp đã được xác minh độc lập trên PostgreSQL 16 bằng Testcontainers.

---

## 1. Công nghệ & Phiên bản đã chọn

| Thành phần | Công nghệ | Phiên bản | Ghi chú tương thích |
|---|---|---|---|
| **Backend** | Java + Spring Boot | Java 21 LTS · Spring Boot 3.4.5 | Yêu cầu JDK 21+. Có sẵn Maven Wrapper (`mvnw.cmd`) dùng Apache Maven 3.9.6 |
| **Kiến trúc Backend** | Modular Monolith | 8 miền nghiệp vụ (SRS Ch. 15) | Một ứng dụng Spring Boot, phân ranh giới theo module nghiệp vụ |
| **Frontend** | ReactJS + Vite + Tailwind CSS | React 19 · Vite 6 · Tailwind 4 | Yêu cầu Node.js 20+ (đã kiểm thử với Node v22.18.0, npm 10.9.3) |
| **Cơ sở dữ liệu** | PostgreSQL | PostgreSQL 16 (Alpine) | Chạy qua Docker Compose kèm healthcheck và named volume |
| **DevOps Local** | Docker Compose + Git | Docker Compose v2+/v5 | Không cần cài PostgreSQL trực tiếp lên Windows |

---

## 2. Cấu trúc thư mục dự án

```text
IT_Japanese_Career_Assistant/
├── .env.example                 # Mẫu biến môi trường (chỉ chứa giá trị minh họa, an toàn để commit)
├── .gitignore                   # Loại trừ file bí mật (.env), thư mục build (target/, node_modules/, dist/)
├── docker-compose.yml           # Định nghĩa dịch vụ PostgreSQL 16 cục bộ
├── README.md                    # Tài liệu hướng dẫn cài đặt, chạy và kiểm tra trên Windows
├── docs/                        # Tài liệu SRS, kế hoạch tuần và dữ liệu mẫu (docs/ijca/)
├── backend/                     # Mã nguồn Backend (Spring Boot + Maven Wrapper)
│   ├── pom.xml                  # Khai báo dependencies và cấu hình build Maven
│   ├── mvnw / mvnw.cmd          # Maven Wrapper giúp chạy Maven không cần cài global
│   └── src/
│       ├── main/
│       │   ├── java/com/ijca/
│       │   │   ├── IjcaApplication.java   # Điểm khởi chạy ứng dụng Spring Boot
│       │   │   ├── shared/                # Hạ tầng dùng chung (CORS, kiểm tra kết nối /internal/system-check)
│       │   │   └── modules/               # Ranh giới 8 module nghiệp vụ theo SRS Ch. 15:
│       │   │                              # identity, career, documents, opportunities,
│       │   │                              # practice, assistant, notifications, operations
│       │   └── resources/
│       │       └── application.yml        # Cấu hình đọc biến môi trường (.env / OS env)
│       └── test/                          # Kiểm thử tự động (JUnit 5 + MockMvc)
└── frontend/                    # Mã nguồn Frontend (ReactJS + JavaScript + Vite + Tailwind CSS)
    ├── package.json             # Dependencies và npm scripts (dev, build, preview)
    ├── vite.config.js           # Cấu hình Vite, Tailwind plugin, đọc VITE_* từ .env gốc
    ├── index.html               # Trang HTML gốc
    └── src/
        ├── main.jsx             # Điểm mount ứng dụng React
        ├── index.css            # Nạp Tailwind CSS
        ├── App.jsx              # Giao diện kiểm tra kết nối Frontend ↔ Backend ↔ PostgreSQL
        └── services/
            └── systemApi.js     # Gọi API kiểm tra kỹ thuật (/internal/system-check, /actuator/health)
```

---

## 3. Yêu cầu môi trường trên Windows

Trước khi chạy, cần đảm bảo máy Windows có:

1. **Java JDK 21** (`java -version` và `javac -version` hiển thị `21.x`).
   - Khuyến nghị thiết lập biến môi trường `JAVA_HOME` trỏ tới thư mục JDK (ví dụ `C:\Program Files\Java\jdk-21.0.10`).
2. **Node.js 20+ và npm** (`node -v`, `npm -v`).
3. **Docker Desktop** đã cài và **đang chạy** (biểu tượng cá voi Docker ở khay hệ thống ở trạng thái *Engine running*).
4. **Git** (`git --version`).
5. *(Tùy chọn)* **Apache Maven** nếu muốn gõ `mvn` toàn cục; nếu chưa cài, dùng `.\mvnw.cmd` có sẵn trong thư mục `backend/`.

---

## 4. Cấu hình biến môi trường

Mở **Windows PowerShell** tại thư mục gốc dự án (`IT_Japanese_Career_Assistant`) và tạo file `.env` từ file mẫu:

```powershell
Copy-Item .env.example .env
```

Mở file `.env` nếu bạn muốn tùy chỉnh cổng hoặc thông tin đăng nhập local (giá trị mặc định đã khớp nhau giữa Docker Compose, Spring Boot và Vite):

| Biến môi trường | Mặc định | Ý nghĩa |
|---|---|---|
| `POSTGRES_DB` / `DB_NAME` | `ijca_db` | Tên database PostgreSQL |
| `POSTGRES_USER` / `DB_USERNAME` | `ijca_user` | Tài khoản kết nối PostgreSQL |
| `POSTGRES_PASSWORD` / `DB_PASSWORD` | `ijca_dev_password_change_me` | Mật khẩu local (đổi tùy ý trong `.env`) |
| `POSTGRES_PORT` / `DB_PORT` | `5432` | Cổng PostgreSQL trên máy |
| `SERVER_PORT` | `8080` | Cổng chạy Backend Spring Boot |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Origin Frontend được phép gọi API |
| `VITE_API_BASE_URL` | `http://localhost:8080` | URL Backend mà Frontend sẽ gọi |

> **Quan trọng:** File `.env` đã được khai báo trong `.gitignore`. Không bao giờ commit `.env` lên Git.

---

## 5. Hướng dẫn khởi động dự án trên Windows PowerShell

### Bước 1: Khởi động PostgreSQL bằng Docker Compose

Mở **Docker Desktop**, đợi Docker Engine khởi động xong, sau đó tại thư mục gốc chạy:

```powershell
docker compose up -d
docker compose ps
```

Khi cột `STATUS` của container `ijca-postgres` hiển thị `Up ... (healthy)` là PostgreSQL đã sẵn sàng.

### Bước 2: Khởi động Backend (Spring Boot)

Mở một cửa sổ PowerShell mới:

```powershell
cd backend
# Nếu máy bạn chưa cấu hình biến môi trường JAVA_HOME toàn cục, chạy thêm dòng sau:
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
# Bật profile local để Flyway chạy V1 và nạp 2 hồ sơ mẫu idempotent (từ ung-vien.json):
$env:SPRING_PROFILES_ACTIVE = "local"

.\mvnw.cmd spring-boot:run
```

*(Nếu bỏ qua `$env:SPRING_PROFILES_ACTIVE = "local"`, Backend chạy ở profile mặc định: Flyway vẫn áp dụng schema `V1`, nhưng **không** nạp dữ liệu mẫu — giống hành vi production.)*

Chờ đến khi log hiển thị: `Started IjcaApplication in ... seconds`.

### Bước 3: Khởi động Frontend (React + Vite)

Mở thêm một cửa sổ PowerShell mới:

```powershell
cd frontend
npm install
npm run dev
```

*(Lệnh `npm install` chỉ cần chạy lần đầu hoặc khi `package.json` thay đổi.)*

---

## 6. Cổng truy cập (Ports)

| Dịch vụ | Địa chỉ | Mục đích |
|---|---|---|
| **Frontend (React + Vite)** | http://localhost:5173 | Giao diện kiểm tra kết nối; các màn hình xem thử DEV: `/onboarding/target?demo=1`, `/profile?demo=1`, `/job-descriptions?demo=1`, `/cvs?demo=1` |
| **Backend (Spring Boot)** | http://localhost:8080 | Máy chủ API |
| **Kiểm tra kỹ thuật hệ thống** | http://localhost:8080/internal/system-check | Kiểm tra Backend + truy vấn thật `SELECT 1` vào PostgreSQL |
| **Spring Boot Actuator Health** | http://localhost:8080/actuator/health | Trạng thái readiness và kết nối DataSource (`components.db`) |
| **Swagger UI (chỉ bật ở `local`)** | http://localhost:8080/swagger-ui.html | Giao diện xem & thử nghiệm các API đã triển khai (tắt mặc định ở production) |
| **OpenAPI 3.1 JSON (`local`)** | http://localhost:8080/v3/api-docs/01-system-internal | Tài liệu OpenAPI thực tế cho nhóm kỹ thuật (nhóm `02-business-api-v1` mở dần từ T004+) |
| **PostgreSQL** | `localhost:5432` | Cơ sở dữ liệu cục bộ |

*(Lưu ý: nếu file `.env` trên máy bạn đang dùng `SERVER_PORT=8081`, thay `8080` bằng `8081` trong các đường dẫn trên.)*

---

## 7. Cách kiểm tra kết nối toàn hệ thống

1. **Qua trình duyệt:** Mở http://localhost:5173.
   - Cả 3 thẻ **Frontend**, **Backend API** và **Cơ sở dữ liệu** hiển thị trạng thái **Đã kết nối**.
   - Phần **Cơ sở dữ liệu** hiển thị `PostgreSQL 16.x`, tên database `ijca_db` và thông báo `Kết nối PostgreSQL và thực thi SELECT 1 thành công.`
2. **Qua PowerShell (CLI):**
   ```powershell
   Invoke-RestMethod http://localhost:8080/internal/system-check | ConvertTo-Json -Depth 4
   Invoke-RestMethod http://localhost:8080/actuator/health | ConvertTo-Json -Depth 4
   ```
3. **Chạy kiểm thử và build tự động:**
   - Kiểm thử Backend (JUnit 5 + MockMvc):
     ```powershell
     cd backend
     .\mvnw.cmd test
     ```
   - Kiểm tra build production Frontend:
     ```powershell
     cd frontend
     npm run build
     ```
   - Chạy kiểm thử Responsive & Preferences E2E Frontend bằng Playwright Chromium độc lập trên Development server (yêu cầu PostgreSQL, Backend và Frontend đang chạy):
     ```powershell
     cd frontend
     npm run test:e2e
     ```
   - Chạy kiểm thử Production Build `dist/` qua Vite Preview (kiểm chứng tải chunk `dist/assets/ja-*.js` và khôi phục khi mất mạng `TC-020`):
     ```powershell
     cd frontend
     npm run build
     npx playwright test --config=playwright.prod.config.js
     ```

---

## 8. Cách dừng hệ thống

- Tại cửa sổ PowerShell chạy **Frontend** và **Backend**: nhấn `Ctrl + C`.
- Dừng container PostgreSQL (vẫn giữ lại dữ liệu trong volume):
  ```powershell
  docker compose down
  ```
- Nếu muốn dừng và **xóa sạch dữ liệu database local** để dựng lại từ đầu:
  ```powershell
  docker compose down -v
  ```

---

## 9. Lỗi thường gặp trên Windows

- **Lỗi `failed to connect to the docker API ... dockerDesktopLinuxEngine`:** Docker Desktop chưa được mở. Hãy mở ứng dụng **Docker Desktop** từ Start Menu và đợi biểu tượng báo *Engine running*.
- **Lỗi `JAVA_HOME not found in your environment` khi chạy `.\mvnw.cmd`:** Đặt tạm biến môi trường trong PowerShell bằng `$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"` hoặc cấu hình vĩnh viễn trong *Environment Variables* của Windows.
- **Trùng cổng `5432`, `8080` hoặc `5173`:** Nếu cổng `8080` đang bị dịch vụ/container Docker khác chiếm, chỉ cần đổi đồng thời `SERVER_PORT` và `VITE_API_BASE_URL` trong `.env` (ví dụ sang `8081` và `http://localhost:8081`) rồi khởi động lại Backend và Frontend. Tương tự với `POSTGRES_PORT` / `DB_PORT` nếu trùng cổng `5432`.
