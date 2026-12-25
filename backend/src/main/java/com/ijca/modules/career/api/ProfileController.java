package com.ijca.modules.career.api;

import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.CurrentAccountProvider;
import com.ijca.shared.api.ProblemResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller cho FR-PRO-002:
 * - AUX-006: GET /api/v1/me/profile (Mở hồ sơ và mục tiêu hiện hành)
 * - API-012: PUT /api/v1/me/profile (Quản lý hồ sơ và dữ kiện theo phiên bản bất biến)
 *
 * Bảo vệ trước khi có T029 (JWT Authentication):
 * 1. Mặc định TẮT qua app.api.profile.enabled=false để không mở công khai API cần xác thực.
 * 2. Luôn lấy chủ sở hữu từ CurrentAccountProvider (BR-004), trả 401 nếu chưa xác thực.
 */
@RestController
@RequestMapping("/api/v1/me/profile")
@ConditionalOnProperty(name = "app.api.profile.enabled", havingValue = "true")
@Tag(name = "PRO", description = "Hồ sơ nghề nghiệp, dự án và dữ kiện có nguồn (FR-PRO-002)")
public class ProfileController {

    private final ProfileUseCase profileUseCase;
    private final CurrentAccountProvider currentAccountProvider;

    public ProfileController(
            ProfileUseCase profileUseCase,
            CurrentAccountProvider currentAccountProvider
    ) {
        this.profileUseCase = profileUseCase;
        this.currentAccountProvider = currentAccountProvider;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "aux_006",
            summary = "Mở hồ sơ và mục tiêu hiện hành",
            description = "Yêu cầu tài khoản đã xác minh (T029). Trả hồ sơ hiện hành (cho phép ban đầu trống), mục tiêu ứng tuyển hiện hành, dự án tách biệt kinh nghiệm làm việc và danh sách dữ kiện/chứng chỉ đã đạt."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Mở hồ sơ và mục tiêu hiện hành thành công",
                    headers = @Header(name = HttpHeaders.ETAG, description = "ETag phiên bản hồ sơ hiện hành (nếu đã có ít nhất 1 phiên bản)"),
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ProfileStateResponse.class))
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
            )
    })
    public ResponseEntity<ProfileStateResponse> getCurrentProfile() {
        UUID ownerId = requireAuthenticatedOwnerId();
        ProfileReadResult result = profileUseCase.getCurrentProfile(ownerId);
        ResponseEntity.BodyBuilder builder = ResponseEntity.ok();
        if (result.etag() != null) {
            builder.header(HttpHeaders.ETAG, result.etag());
        }
        return builder.body(result.body());
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "api_012",
            summary = "Quản lý hồ sơ và dữ kiện",
            description = "Yêu cầu tài khoản đã xác minh (T029). Lưu phiên bản hồ sơ bất biến mới (parentId nối bản cũ), tách biệt dự án học tập/cá nhân/nhóm khỏi kinh nghiệm đi làm, phân tách chứng chỉ đã đạt/đang chờ kết quả/dự kiến, hỗ trợ Idempotency-Key và If-Match/If-None-Match."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "200, profileVersionId và danh sách mục cần xác nhận",
                    headers = @Header(name = HttpHeaders.ETAG, description = "ETag phiên bản hồ sơ mới (ví dụ \"v1\")"),
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ProfileUpdateResponse.class))
            ),
            @ApiResponse(
                    responseCode = "400",
                    description = "Thiếu hoặc sai cú pháp header / JSON",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "401",
                    description = "Cần xác thực lại",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "403",
                    description = "Tài khoản chưa xác minh hoặc thiếu quyền chức năng (BR-004)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Không tìm thấy ID tài nguyên trong phạm vi chủ sở hữu (BR-004: ID thuộc tài khoản khác hoặc không tồn tại)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Xung đột khóa Idempotency-Key",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "412",
                    description = "Không còn đúng phiên bản yêu cầu (BR-030)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "Dữ liệu chưa đáp ứng điều kiện nghiệp vụ (URL HTTPS, khoảng ngày, loại dự án, trạng thái chứng chỉ...)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<ProfileUpdateResponse> upsertProfile(
            @Parameter(description = "Khóa chống trùng lặp 16-128 ký tự (bắt buộc)", required = true)
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "ETag bản gốc khi sửa hồ sơ đã tồn tại (ví dụ \"v1\")")
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Parameter(description = "Dùng giá trị * khi PUT tạo phiên bản hồ sơ đầu tiên; chỉ gửi một trong hai điều kiện")
            @RequestHeader(name = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch,
            @RequestBody UpdateProfileRequest request
    ) {
        UUID ownerId = requireAuthenticatedOwnerId();
        ProfileUpdateResult result = profileUseCase.upsertProfile(
                ownerId,
                request,
                idempotencyKey,
                ifMatch,
                ifNoneMatch
        );
        return ResponseEntity.ok()
                .header(HttpHeaders.ETAG, result.etag())
                .body(result.body());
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
