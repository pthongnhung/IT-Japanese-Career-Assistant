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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller cho API-011 (PUT /api/v1/me/target - FR-PRO-001).
 *
 * Bảo vệ trước khi có T029 (JWT Authentication):
 * 1. Controller mặc định TẮT qua app.api.career-target.enabled=false để không mở công khai API cần xác thực.
 * 2. Luôn suy ra chủ thể từ CurrentAccountProvider (BR-004), không nhận ownerId/userId từ client;
 *    trả HTTP 401 Unauthorized nếu chưa xác thực.
 * 3. Không tạo thêm endpoint ngoài phạm vi hợp đồng T005.
 */
@RestController
@RequestMapping("/api/v1/me/target")
@ConditionalOnProperty(name = "app.api.career-target.enabled", havingValue = "true")
@Tag(name = "PRO", description = "Hồ sơ nghề nghiệp và mục tiêu ứng tuyển (FR-PRO-001)")
public class CareerTargetController {

    private final CareerTargetUseCase careerTargetUseCase;
    private final CurrentAccountProvider currentAccountProvider;

    public CareerTargetController(
            CareerTargetUseCase careerTargetUseCase,
            CurrentAccountProvider currentAccountProvider
    ) {
        this.careerTargetUseCase = careerTargetUseCase;
        this.currentAccountProvider = currentAccountProvider;
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "api_011",
            summary = "Xác định mục tiêu ứng tuyển",
            description = "Yêu cầu tài khoản đã xác minh (T029). Lưu đủ 4 trường bắt buộc (roleCode, level, japaneseLevel, goal) với Idempotency-Key (16-128 ký tự) và điều kiện phiên bản If-Match hoặc If-None-Match: *."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "200, targetId và revision",
                    headers = @Header(name = HttpHeaders.ETAG, description = "ETag phiên bản mục tiêu hiện hành (ví dụ \"v1\")"),
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = CareerTargetResponse.class))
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
                    description = "Tài khoản chưa xác minh hoặc không đủ quyền",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Xung đột khóa Idempotency-Key (tái sử dụng với nội dung khác)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "412",
                    description = "Không còn đúng phiên bản yêu cầu (BR-030)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "Dữ liệu chưa đáp ứng điều kiện nghiệp vụ (roleCode, level, japaneseLevel, goal)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<CareerTargetResponse> upsertTarget(
            @Parameter(description = "Khóa chống trùng lặp 16-128 ký tự (bắt buộc)", required = true)
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "ETag bản gốc khi sửa mục tiêu đã tồn tại (ví dụ \"v1\")")
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Parameter(description = "Dùng giá trị * khi PUT tạo mục tiêu lần đầu; chỉ gửi một trong hai điều kiện")
            @RequestHeader(name = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch,
            @RequestBody UpdateCareerTargetRequest request
    ) {
        UUID ownerId = requireAuthenticatedOwnerId();
        CareerTargetResult result = careerTargetUseCase.upsertCareerTarget(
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
