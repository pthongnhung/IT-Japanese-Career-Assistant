# Báo cáo kiểm thử & Nhật ký lỗi T008 – Duyệt từng dòng yêu cầu JD & Lưu phiên bản đã chốt bất biến (`AUX-013`, `FR-JD-001`, `UC-010`, `UX-04`)

- **Dự án:** IT Japanese Career Assistant (IJCA)
- **Nhánh làm việc:** `feature/T008-jd-review` (tách từ `develop` tại `9693657263d2e09b996d019a715734cec0eba4e0`)
- **Tham chiếu Stitch:** Desktop VI `24a779b090244a1697771588f5deca69` · Mobile JA `127e5125ada0411a9793e0374b36ae09` (Project `7417728964813785770`, Design System `assets/14990303654192124401`)
- **Dữ liệu đo & bằng chứng cục bộ:** [`metrics.json`](metrics.json) · `playwright-results.json`, `playwright-prod-results.json`, `reg-t003b-t004c-results.json`, `reg-t005c-results.json`, `reg-t006-results.json`, `reg-t007-results.json`, `screenshots/`, `stitch-ref/` *(6 tệp JSON thô & 6 ảnh chụp lưu cục bộ, không đưa lên Git)* · 18 tệp `backend/target/surefire-reports/TEST-*.xml`

---

## 1. Nhật ký lỗi & rà soát đã phát hiện, xin duyệt và kiểm thử lại (`T008-L01` – `T008-L04`)

*(Lưu giữ đầy đủ lịch sử kết quả trước/sau sửa của từng mã theo đúng quy tắc báo lỗi.)*

| Mã | Mô tả ngắn & Mức ảnh hưởng | Kết quả trước sửa | Phương án đã duyệt | Kết quả sau sửa |
|---|---|---|---|---|
| **T008-L01** | Test rollback nguyên tử trong `JdReviewApprovalApiIntegrationTest.java` gọi qua `MockMvc` khi `@MockitoSpyBean IdempotencyPort.storeRecord(any())` ném `DataRetrievalFailureException`; do `GlobalExceptionHandler.java` cố ý không bắt generic `RuntimeException`, `MockMvc` ném `ServletException` thay vì trả HTTP `500` *(Thấp — chỉ ở kịch bản test)* | **FAIL / 1 Error** (`78/79` trên `.\mvnw.cmd clean verify`) | **Phương án A:** Chỉ sửa đoạn test rollback trong `JdReviewApprovalApiIntegrationTest.java` gọi trực tiếp `JobDescriptionUseCase` (đồng nhất T006), xác minh `DataRetrievalFailureException` và kiểm tra trực tiếp PostgreSQL Testcontainers (`1` `jd_version` `v1` `approvedAt == null`, `3` `jd_requirement` nháp, `0` `jd_requirement_decision`). Không sửa mã nghiệp vụ hoặc `GlobalExceptionHandler.java`. | **PASS (`79/79`)** |
| **T008-L02** | Sai lệch số liệu & mô tả trong báo cáo nghiệm thu T008: (1) báo cáo chat ghi nhầm 19 thay vì 18 tệp Backend; (2) báo cáo ghi nhầm `"chặn trường thừa 400"` trong khi code & test trả `422`; (3) báo cáo ghi nhầm mock rollback là `JdRequirementDecisionRepository.saveAll(...)` thay vì `IdempotencyPort.storeRecord(any())`; (4) thiếu bản JSON cục bộ cho hồi quy T003B–T005C *(Trung bình — sai lệch tài liệu)* | **FAIL (sai lệch tài liệu)** | Đính chính toàn bộ số liệu trong `T008-test-report.md` (`18 Backend + 8 Frontend + 6 Docs = 32 tệp`, trường thừa trả `422`, mock rollback là `IdempotencyPort.storeRecord(any())`) và lưu đủ 6 tệp JSON thô cục bộ cho tất cả bộ Playwright. | **PASS** (đối chiếu khớp 100% Git, Surefire XML và 6 JSON thô) |
| **T008-L03** | Khác biệt giữa `BR-030` (`412`) và `AUX-013` (`409`, không khai báo header `If-Match`) trên luồng mặc định Frontend → Backend *(Trung bình — thống nhất tài liệu hợp đồng)* | Cần chốt thiết kế giữa `409` và `412` | **Phương án A:** Giữ nguyên mã nghiệp vụ Backend & Frontend, không sửa SRS/OpenAPI; cập nhật `docs/api/T008-jd-review.md` giải thích rõ `409 VERSION_CONFLICT` (không có `If-Match`), `412 VERSION_CONFLICT` (có `If-Match` sai ETag), `409 IDEMPOTENCY_CONFLICT` (`BR-011`) và cách Frontend xử lý đồng nhất, giữ bản nháp. | **PASS** (đã cập nhật `docs/api/T008-jd-review.md`, giữ nguyên code nghiệp vụ) |
| **T008-L04** | Khoảng trống khẳng định kiểm thử ở biên hợp đồng & đồng thời: (1) giữ bản nháp ngay sau `412`; (2) trường `ownerId` thừa cấp root trả `422`; (3) đối chứng UUID không tồn tại cùng trả `404` với ID người khác; (4) đọc lại toàn bộ `v2` & quyết định `v2` sau khi tạo `v3`; (5) khẳng định `AopUtils.isAopProxy(jobDescriptionUseCase)` và đối chiếu rollback bằng `jdbcTemplate` trực tiếp; (6) hai tài khoản khác nhau lưu đồng thời trên 2 JD độc lập *(Thấp–Trung bình)* | Thiếu 6 khẳng định / ca kiểm thử tường minh | Bổ sung đủ 6 kiểm thử trong `JdReviewApprovalApiIntegrationTest.java` (cơ chế `ThreadLocal` chỉ nằm trong stub test `MutableReviewAccountProvider`) và `t008-api-contract.spec.js`. Không sửa mã nghiệp vụ. | **PASS (`80/80` Backend, `15/15` Playwright T008, `201/201` toàn hệ thống)** |

Không phát sinh lỗi mới (`T008-L05`) nào trong toàn bộ lượt kiểm thử lại.

---

## 2. Tổng hợp kết quả kiểm thử & build (Lượt cuối sau `T008-L02` – `T008-L04`)

> Lưu ý phân loại: `npm run build` là bước kiểm tra build sản phẩm (không cộng vào tổng **201** bài test tự động). Bằng chứng được tách rõ theo môi trường: **PostgreSQL 16 thật (Testcontainers)**, **HTTP mock hợp đồng**, **DEV demo trong bộ nhớ** và **Production Preview `dist/`**.

| Hạng mục | Môi trường / Nguồn bằng chứng thực tế | Kết quả cuối | Ghi chú chi tiết |
|---|---|---:|---|
| **Backend (`.\mvnw.cmd clean verify`)** | PostgreSQL 16 thật (Testcontainers `ijca_test_clean`) + Flyway `V1–V4` + ArchUnit `7/7` + OpenAPI 3.1 · 18 tệp `backend/target/surefire-reports/TEST-*.xml` | **80/80 PASS** (`01:10`) | `JobDescriptionApiDisabledByDefaultTest` (`1/1`: `POST`, `GET`, `PUT /requirements` trả `404` khi cờ tắt); `JdReviewApprovalApiIntegrationTest` (`5/5`: `v1→v2→v3` kèm đọc lại chi tiết `v2` + quyết định bất biến sau `v3`; `TC-049`/`TC-050` cụm lặp + emoji + `UNCLEAR` rỗng/null; biên `0`/`100`/`101` dòng; trường thừa cấp phần tử & `ownerId` cấp root trả `422`; ID trùng/sai phiên bản `422`; ID khác chủ & UUID không tồn tại cùng trả `404`; quote bịa `422`; quyền `401`/`403` kiểm trước Idempotency replay; `AopUtils.isAopProxy` + rollback `IdempotencyPort.storeRecord` xác minh qua `jdbcTemplate`; 2 tab cùng chủ `[200, 409]`; `If-Match` sai trả `412`; 2 tài khoản khác nhau lưu đồng thời 2 JD độc lập `[200, 200]` không rò rỉ chủ sở hữu); toàn bộ T002–T007 |
| **Frontend T008 (`npx playwright test --config=playwright.t008.config.js`)** | Chromium DEV Demo (`?demo=1`) + HTTP Mock `AUX-013` · `docs/ijca/testing/T008/playwright-results.json` (`expected=15, unexpected=0`) | **15/15 PASS** (`53.2s`) | `10/10` viewport × VI/JA (`1280×620`, `1366×650`, `768×1024`, `390×844`, `360×800`) đạt `overflowX = 0`, `overflow-x !== hidden`, `0` lỗi Console; `2/2` hợp đồng HTTP `AUX-013` (chỉ gửi dòng đã xác nhận, `Idempotency-Key` retry, `v1→v2→v3`, giữ bản nháp và nội dung chỉnh sửa sau cả `409 VERSION_CONFLICT` lẫn `412 VERSION_CONFLICT`, `403`, `404`, `409 IDEMPOTENCY_CONFLICT`, khóa double-submit); `1/1` quy trình duyệt từng dòng + giám sát mạng `L09` từ trước khi mở trang + `0` rò rỉ storage/URL/console; `1/1` `TC-050`; `1/1` `I18N-04` IME tiếng Nhật khi sửa nội tuyến |
| **Production Preview `dist/` (`playwright.prod.config.js`)** | Bản build `dist/` nối Backend tạm chỉ-đọc `8082` (`SPRING_FLYWAY_ENABLED=false`, `ACAO=http://127.0.0.1:4173`) · `docs/ijca/testing/T008/playwright-prod-results.json` (`expected=6, unexpected=0`) | **6/6 PASS** (`12.4s`) | `2/2` T004C + `1/1` T005C + `1/1` T006 + `1/1` T007 + `1/1` T008 (`/job-descriptions?demo=1` trên `dist/` tắt hoàn toàn DEV demo, không gửi `PUT .../requirements` khi chưa xác thực); đã tắt sạch Backend tạm `8082` |
| **Hồi quy T003B + T004C (`npm run test:e2e`)** | Chromium · `docs/ijca/testing/T008/reg-t003b-t004c-results.json` (`expected=45, unexpected=0`) | **45/45 PASS** | 19 T003B + 26 T004C; khôi phục nguyên trạng báo cáo & metrics cũ |
| **Hồi quy T005C (`playwright.t005c.config.js`)** | Chromium · `docs/ijca/testing/T008/reg-t005c-results.json` (`expected=23, unexpected=0`) | **23/23 PASS** | Khôi phục nguyên trạng báo cáo & metrics cũ |
| **Hồi quy T006 (`playwright.t006.config.js`)** | Chromium · `docs/ijca/testing/T008/reg-t006-results.json` (`expected=14, unexpected=0`) | **14/14 PASS** (`25.6s`) | Khôi phục nguyên trạng báo cáo & metrics cũ |
| **Hồi quy T007 (`playwright.t007.config.js`)** | Chromium · `docs/ijca/testing/T008/reg-t007-results.json` (`expected=18, unexpected=0`) | **18/18 PASS** (`30.1s`) | Không ảnh hưởng luồng trích xuất T007; khôi phục nguyên trạng báo cáo & metrics T007 |
| **Tổng test tự động đã xác minh** | `80 Backend + 121 Playwright` (đối chiếu 18 XML + 6 JSON) | **201/201 PASS** | `0` fail, `0` error, `0` skipped, `0` flaky |
| **Frontend Production Build (`npm run build`)** | Build thật (`vite build`) — *không tính vào số test* | **PASS** (`2.22s` / `2.05s`) | 55 modules, tách riêng chunk `dist/assets/ja-llRrDcKk.js` (`27.09 kB`) |
| **Luồng End-to-End thật có JWT + `FR-DATA-001` + `ai_job` dùng chung** | Phụ thuộc T029 / FR-DATA-001 / assistant `ai_job` | **BLOCKED** | `app.api.job-descriptions.enabled=false` mặc định trước T029; `DefaultJdContentPermissionPort` fail-closed (`403`). Không đánh dấu PASS. |
| **Kiểm thử thủ công trên điện thoại thật & bộ gõ tiếng Nhật Windows thực tế** | Thủ công | **CHƯA KIỂM** | Chờ kiểm tra trực tiếp trên thiết bị thật |

---

## 3. Thống kê chính xác tệp T008 theo Git (`32 tệp` dự kiến commit)

- **Backend & Migration — 18 tệp** (`8 M + 10 ??`):
  - Migration mới (`1 ??`): `backend/src/main/resources/db/migration/V4__add_jd_review_decisions.sql`
  - Sửa (`8 M`): `JobDescriptionController.java`, `JobDescriptionUseCase.java`, `JobDescriptionService.java`, `JdRequirement.java`, `JdVersion.java`, `JdRequirementRepository.java`, `JdVersionRepository.java`, `JobDescriptionApiDisabledByDefaultTest.java`
  - Thêm mới (`9 ??`): `ApproveJdRequirementsRequest.java`, `ApproveJdRequirementsResponse.java`, `ApprovedJdRequirementItem.java`, `JdRequirementDecisionView.java`, `ReviewRequirementInput.java`, `JdRequirementDecision.java`, `JdRequirementDecisionType.java`, `JdRequirementDecisionRepository.java`, `JdReviewApprovalApiIntegrationTest.java`
- **Frontend & Kiểm thử Playwright — 8 tệp** (`4 M + 4 ??`):
  - Sửa (`4 M`): `JobDescriptionPage.jsx`, `jobDescriptionApi.js`, `vi.js`, `ja.js`
  - Thêm mới (`4 ??`): `frontend/playwright.t008.config.js`, `frontend/tests/t008/t008-ui-responsive.spec.js`, `frontend/tests/t008/t008-api-contract.spec.js`, `frontend/tests/prod-preview/t008-prod-preview.spec.js`
- **Tài liệu & Báo cáo T008 — 6 tệp** (`2 M + 4 ??`):
  - Sửa (`2 M`): `README.md`, `docs/ijca/stitch/DESIGN.md`
  - Thêm mới (`4 ??`): `docs/api/T008-jd-review.md`, `docs/ijca/stitch/T008-UI.md`, `docs/ijca/testing/T008/T008-test-report.md`, `docs/ijca/testing/T008/metrics.json`
- **Tệp T008 cục bộ không đưa lên Git (`12 ??`):** 6 tệp JSON thô (`playwright-results.json`, `playwright-prod-results.json`, `reg-t003b-t004c-results.json`, `reg-t005c-results.json`, `reg-t006-results.json`, `reg-t007-results.json`), 4 ảnh React trong `docs/ijca/testing/T008/screenshots/` và 2 ảnh Stitch trong `docs/ijca/testing/T008/stitch-ref/`.

---

## 4. Xác minh bảo toàn môi trường cục bộ

- **PostgreSQL cục bộ (`ijca_db`):** `flyway_schema_history` vẫn dừng tại `V1`, `V2`, `V3` (`3` dòng), `table_count = 11` (chưa áp dụng `V4` lên `ijca_db`, không thay đổi dữ liệu cục bộ).
- **Cổng tạm `8082`:** Đã tắt hoàn toàn (`Port8082Open=False`).
- **Dịch vụ cục bộ đang chạy:** Backend `http://localhost:8081/actuator/health` (`200 OK`), Frontend `http://localhost:5173` (`200 OK`).
- **Trạng thái Git:** Nhánh `feature/T008-jd-review`, `0` tệp staged, chưa commit/push/merge; bảo toàn nguyên vẹn `docs/ijca/testing/T004C/metrics.json` và 26 tệp cục bộ T005C–T007.
