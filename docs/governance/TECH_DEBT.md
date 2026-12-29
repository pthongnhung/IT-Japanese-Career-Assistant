# TECH_DEBT · Danh sách Nợ Kỹ thuật Đã Xác minh

Chỉ ghi nhận các mục có bằng chứng thực tế từ mã nguồn và gắn kế hoạch xử lý theo Sprint (không refactor lan man ngoài phạm vi Sprint).

| ID | Mức độ | Vị trí thực tế | Mô tả vấn đề | Sprint dự kiến xử lý |
|---|---|---|---|---|
| `TD-001` | **CAO** | `CvService.java:326` | **N+1 Query trong `listCvs()`:** Gọi `cvVersionRepository.findByIdAndUserId(...)` bên trong vòng lặp `for (Cv cv : page)` (tối đa 20 truy vấn thừa + parse JSONB đếm `confirmedFactCount`) và lọc `query`/`cursor` trên RAM. | **S2** |
| `TD-002` | **CAO** | `frontend/src/App.jsx` & `dist/assets/index-*.js` (`544.76 kB`) | Import tĩnh cả 5 màn hình lớn gây cảnh báo Vite `> 500 kB` và chưa dùng `react-router-dom`. | **S2** (`react-router-dom` + `React.lazy()`) |
| `TD-003` | **CAO** | `jdMatching.js` (983) · `cvBuilder.js` (448) · `jobDescription.js` (419) | Trùng lặp logic nghiệp vụ giữa Frontend DEV Demo và Backend Java (`JdEvidenceMatchingEngine`, `CvContentAssembler`, `LocalSimulatedJdExtractor`). | **S2** (chuyển sang API thật sau S1, loại bỏ dần nhánh demo trùng) |
| `TD-004` | **TRUNG BÌNH** | `JobDescriptionPage.jsx` (2.054), `ProfilePage.jsx` (1.887), `CvBuilderPage.jsx` (1.363), `CareerTargetPage.jsx` (1.075), `JobDescriptionService.java` (1.678), `ProfileService.java` (1.533) | File quá lớn (God Component / God Service), khó đọc và dễ xung đột khi sửa. | **Tách dần** khi chạm vào từng module ở **S2–S5** |
| `TD-005` | **TRUNG BÌNH** | 5 Backend Services & 5 Frontend `*Api.js` | Lặp hàm `requireVerifiedActiveAccount(UUID)` ở 5 Service Backend và lặp logic parse `ProblemResponse` / `Idempotency-Key` ở 5 API client Frontend. | **S1–S2** (`VerifiedAccountGuard` + `httpClient.js`) |
| `TD-006` | **TRUNG BÌNH** | `GlobalExceptionHandler.java` | Chưa có handler cho `MissingServletRequestParameterException` và `MethodArgumentTypeMismatchException`. | **S1** |
| `TD-007` | **TRUNG BÌNH** | `LocalSimulatedJdExtractor.java` (T007) | Hạn chế `COMPOUND_JP_AND`: tách nhầm chữ `と` bên trong cụm kỹ năng tiếng Nhật (ví dụ `SELECTとJOIN`). | **S4** (khi hợp nhất JD extractor với `ai_job`) |
| `TD-008` | **TRUNG BÌNH** | `T010` / `FR-CV-003` vs `API-019` | `POST /api/v1/cvs` (`additionalProperties: false`) chưa có `selectedFactIds`, nên bản đầu `rev=1` lấy toàn bộ dữ kiện đã xác nhận của `profileVersionId`. **Quyết định đã duyệt:** Giữ nguyên `API-019`, xử lý chọn/ẩn từng mục qua `API-020` ở S3. | **S3** (`API-020`) |
| `TD-009` | **THẤP** | `opportunities` (`GET /api/v1/jobs/{id}`) | T007 đang chạy trích xuất đồng bộ cục bộ trong `opportunities` thay vì hàng đợi `ai_job` dùng chung. | **S4** (`assistant` module `T015`) |
