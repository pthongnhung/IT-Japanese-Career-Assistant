package com.ijca.modules.documents.api;

import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.CurrentAccountProvider;
import com.ijca.shared.api.ProblemResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller cho T010 (FR-CV-003, UC-008):
 * - API-019: POST /api/v1/cvs (201 Created — tạo CV mới hoặc sao chép CV độc lập từ dữ kiện đã xác nhận)
 * - AUX-009: GET /api/v1/cvs (200 OK — liệt kê CV của chính chủ theo tên hoặc thời gian cập nhật, hỗ trợ cursor)
 * - AUX-026: GET /api/v1/catalog (200 OK — đọc danh mục mẫu CV đã phát hành theo ngôn ngữ)
 *
 * Mặc định TẮT qua app.api.cvs.enabled=false trước khi có JWT Authentication (T029).
 */
@RestController
@RequestMapping("/api/v1")
@ConditionalOnProperty(name = "app.api.cvs.enabled", havingValue = "true")
public class CvController {

    private final CvUseCase cvUseCase;
    private final CurrentAccountProvider currentAccountProvider;

    public CvController(CvUseCase cvUseCase, CurrentAccountProvider currentAccountProvider) {
        this.cvUseCase = cvUseCase;
        this.currentAccountProvider = currentAccountProvider;
    }

    @PostMapping(
            path = "/cvs",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Tag(name = "CV", description = "Tạo và quản lý nhiều CV độc lập từ dữ kiện đã xác nhận (FR-CV-003)")
    @Operation(
            operationId = "api_019",
            summary = "Tạo và quản lý nhiều CV",
            description = "Tài khoản đã xác minh. Kiểm tra chủ sở hữu của mọi ID ở máy chủ (BR-004). Tên 1–100 ký tự, mẫu hỗ trợ ngôn ngữ đã chọn (TC-038), chỉ lấy dữ kiện đã xác nhận (BR-007). Sao chép qua parentId tạo cvId mới độc lập không làm thay đổi CV gốc (TC-037, BR-008, BR-016)."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "201 Created — cvId và versionId độc lập kèm nội dung đã xác nhận",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = CreateCvResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Thiếu hoặc sai Idempotency-Key / JSON không hợp lệ",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Cần xác thực lại",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Tài khoản chưa xác minh hoặc không đủ quyền",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Không tìm thấy hồ sơ, JD, bản cha hoặc mẫu CV trong phạm vi chủ sở hữu (BR-004)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Mẫu CV đã ngừng phát hành (TEMPLATE_DEPRECATED kèm mẫu thay thế) hoặc xung đột Idempotency-Key",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "Tên không hợp lệ, mẫu không hỗ trợ ngôn ngữ (TC-038), hồ sơ chưa có dữ kiện xác nhận hoặc trường thừa",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<CreateCvResponse> createCv(
            @Parameter(description = "Khóa chống trùng lặp 16–128 ký tự (bắt buộc)", required = true)
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody CreateCvRequest request
    ) {
        UUID ownerId = requireAuthenticatedOwnerId();
        CreateCvResponse response = cvUseCase.createCv(ownerId, request, idempotencyKey);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping(path = "/cvs", produces = MediaType.APPLICATION_JSON_VALUE)
    @Tag(name = "CV", description = "Tạo và quản lý nhiều CV độc lập từ dữ kiện đã xác nhận (FR-CV-003)")
    @Operation(
            operationId = "aux_009",
            summary = "Liệt kê CV theo tên hoặc thời gian cập nhật",
            description = "Tài khoản đã xác minh. Chỉ trả danh sách CV thuộc chính chủ (BR-004), hỗ trợ tìm theo tên (query) và phân trang keyset (cursor)."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "200 OK — danh sách CV và nextCursor",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = CvListResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Cursor phân trang không hợp lệ",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Cần xác thực lại",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Tài khoản chưa xác minh hoặc không đủ quyền",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "Từ khóa tìm kiếm vượt quá 100 ký tự",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<CvListResponse> listCvs(
            @Parameter(description = "Con trỏ phân trang keyset")
            @RequestParam(name = "cursor", required = false) String cursor,
            @Parameter(description = "Từ khóa tìm theo tên CV (1–100 ký tự)")
            @RequestParam(name = "query", required = false) String query
    ) {
        UUID ownerId = requireAuthenticatedOwnerId();
        return ResponseEntity.ok(cvUseCase.listCvs(ownerId, cursor, query));
    }

    @GetMapping(path = "/catalog", produces = MediaType.APPLICATION_JSON_VALUE)
    @Tag(name = "CV", description = "Tạo và quản lý nhiều CV độc lập từ dữ kiện đã xác nhận (FR-CV-003)")
    @Operation(
            operationId = "aux_026",
            summary = "Đọc danh mục và mẫu đã được phát hành",
            description = "Tài khoản đã xác minh. Trả danh mục mẫu CV đang phát hành (PUBLISHED) với nhãn theo locale (vi hoặc ja) và danh sách ngôn ngữ hỗ trợ."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "200 OK — danh mục mẫu CV đã phát hành",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = CatalogResponse.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Cần xác thực lại",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Tài khoản chưa xác minh hoặc không đủ quyền",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "Thiếu hoặc sai loại danh mục / ngôn ngữ locale (vi hoặc ja)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<CatalogResponse> getCatalog(
            @Parameter(description = "Loại danh mục (ví dụ CV_TEMPLATE)", required = true)
            @RequestParam(name = "kind", required = false) String kind,
            @Parameter(description = "Ngôn ngữ hiển thị (vi hoặc ja)", required = true)
            @RequestParam(name = "locale", required = false) String locale
    ) {
        UUID ownerId = requireAuthenticatedOwnerId();
        return ResponseEntity.ok(cvUseCase.getCatalog(ownerId, kind, locale));
    }

    private UUID requireAuthenticatedOwnerId() {
        return currentAccountProvider.getCurrentAccountId()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "UNAUTHORIZED",
                        "auth.required",
                        List.of(),
                        false
                ));
    }
}
