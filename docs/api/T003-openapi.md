# T003A · Tài liệu OpenAPI 3.1 và Swagger UI

**Dự án:** IT Japanese Career Assistant (IJCA)  
**Phạm vi:** T003A — Cấu hình `springdoc-openapi` cho môi trường phát triển, phân biệt API đã triển khai với hợp đồng SRS dự kiến, và thiết lập kiểm tra tự động hợp đồng OpenAPI 3.1.

---

## 1. Phân biệt 3 nhóm API trong dự án

| Nhóm API | Nguồn định nghĩa | Trạng thái ở T003A |
|---|---|---|
| **API kỹ thuật kiểm tra hệ thống** | `SystemStatusController`, Spring Boot Actuator | **Đã triển khai và đang hoạt động** (`GET /internal/system-check`, `GET /actuator/health`, `GET /actuator/info`). Không thuộc hợp đồng nghiệp vụ `/api/v1`. |
| **API nghiệp vụ thực tế (`/api/v1/**`)** | Các module `identity`, `career`, `documents`, `opportunities`, `practice`, `assistant`, `notifications`, `operations` | **Chưa triển khai ở T003A** (nhóm Swagger `02-business-api-v1` cố tình để rỗng `{}`; không tạo API giả). Sẽ mở dần từ `T004` trở đi. |
| **Hợp đồng API dự kiến toàn dự án** | [docs/ijca/srs/openapi.yaml](../ijca/srs/openapi.yaml) (`OpenAPI 3.1.0`, server `/api/v1`) | **Tài liệu chuẩn hóa để đối chiếu và validate tự động** trong local & CI; không sinh tự động toàn bộ Controller/Entity từ YAML và không sửa nội dung gốc. |

---

## 2. Cấu hình Springdoc OpenAPI & An toàn Production

- **Thư viện:** `org.springdoc:springdoc-openapi-starter-webmvc-ui:2.8.8` (tương thích Java 21 + Spring Boot 3.4.5 + OpenAPI 3.1).
- **Bảo mật mặc định cho production:** Trong `backend/src/main/resources/application.yml`, cả `springdoc.api-docs.enabled` và `springdoc.swagger-ui.enabled` đều đặt **`false`** (test `OpenApiDisabledByDefaultTest` kiểm chứng HTTP `404` khi mặc định tắt).
- **Bật trong môi trường phát triển (`local`):** `backend/src/main/resources/application-local.yml` bật `springdoc.api-docs.enabled: true` và `springdoc.swagger-ui.enabled: true`, kèm `OpenApiConfig.java` phân nhóm:
  - `01-system-internal`: `pathsToMatch("/internal/**")` — chứa `GET /internal/system-check`.
  - `02-business-api-v1`: `pathsToMatch("/api/v1/**")` — sẵn sàng cho các module nghiệp vụ từ T004+.

---

## 3. Cách truy cập Swagger UI & OpenAPI JSON (môi trường local)

Khi Backend đang chạy với profile `local` ở cổng `8081` (theo `.env` hiện tại):

| Tài nguyên | Đường dẫn | Mô tả |
|---|---|---|
| **Swagger UI** | http://localhost:8081/swagger-ui.html (chuyển hướng tới `/swagger-ui/index.html`) | Giao diện tương tác kiểm thử API đã triển khai |
| **OpenAPI JSON nhóm kỹ thuật** | http://localhost:8081/v3/api-docs/01-system-internal | Đặc tả OpenAPI 3.1 thực tế của `/internal/**` |
| **OpenAPI JSON nhóm nghiệp vụ v1** | http://localhost:8081/v3/api-docs/02-business-api-v1 | Đặc tả OpenAPI 3.1 của `/api/v1/**` (hiện `paths: {}`) |
| **Swagger Config** | http://localhost:8081/v3/api-docs/swagger-config | Danh sách nhóm API hiển thị trên Swagger UI |

---

## 4. Danh sách API thực sự đang hoạt động ở T003A

| Phương thức | Đường dẫn | Nhóm | Chức năng |
|---|---|---|---|
| `GET` | `/internal/system-check` | Kỹ thuật (T001) | Kiểm tra trạng thái Backend, thực thi `SELECT 1` và đọc phiên bản PostgreSQL |
| `GET` | `/actuator/health` | Kỹ thuật (Actuator) | Kiểm tra `liveness`, `readiness` và kết nối DataSource PostgreSQL |
| `GET` | `/actuator/info` | Kỹ thuật (Actuator) | Metadata ứng dụng (`name`, `architecture`, `stage`) |
| `GET` | `/swagger-ui.html`, `/v3/api-docs/*` | Dev-only (`local`) | Tài liệu OpenAPI 3.1 và Swagger UI (chỉ mở khi profile `local`) |

---

## 5. Cách chạy kiểm tra hợp đồng OpenAPI 3.1 tại local (Windows PowerShell)

Bộ kiểm tra `OpenApiContractValidationTest` dùng **SnakeYAML (`SafeConstructor`)** để giải tham chiếu hơn 200 YAML 1.2 anchors/aliases (`&id001/*id001`, `&id002/*id002`, `&id003/*id003`) mà **không sửa file gốc**, sau đó đưa vào **`OpenAPIV3Parser` (`swagger-parser` 2.1.25)** để kiểm tra:
- Cú pháp YAML 1.2 & cấu trúc OpenAPI `3.1.0` không lỗi parser.
- Có `info.title`, `info.version`, `servers` chứa `/api/v1`.
- Mọi operation đều có `operationId` không rỗng và **duy nhất toàn hợp đồng**, có `summary`, `tags`, `responses`.
- Mọi con trỏ `$ref` nội bộ (`#/...`) đều trỏ tới định nghĩa tồn tại.

```powershell
cd D:\IT_Japanese_Career_Assistant\backend
$env:JAVA_HOME = "C:\Program Files\Java\jdk-21.0.10"
.\mvnw.cmd test "-Dtest=OpenApiContractValidationTest,OpenApiDisabledByDefaultTest,OpenApiLocalDocsEnabledTest"
```

---

## 6. Lỗi thường gặp & Cách xử lý

- **Swagger UI trả `404`:** Kiểm tra bạn đã bật `$env:SPRING_PROFILES_ACTIVE = "local"` trước khi chạy `.\mvnw.cmd spring-boot:run` chưa. Profile mặc định tắt Swagger để an toàn cho production.
- **Lỗi alias YAML khi dùng công cụ parse OpenAPI 3.0 cũ:** File `docs/ijca/srs/openapi.yaml` là OpenAPI `3.1.0` có dùng YAML 1.2 alias (`*id001`, `*id002`, `*id003`); hãy dùng `OpenApiContractValidationTest` (hoặc trình phân tích hỗ trợ đầy đủ YAML 1.2 + OpenAPI 3.1).
