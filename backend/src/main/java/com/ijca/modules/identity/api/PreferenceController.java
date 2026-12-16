package com.ijca.modules.identity.api;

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
 * REST Controller cho API-010 (PUT /api/v1/me/preferences) và AUX-005 (GET /api/v1/me/preferences).
 *
 * Bảo vệ trước khi có T029 (JWT Authentication):
 * 1. Controller mặc định TẮT qua app.api.preferences.enabled=false để không mở công khai API cần xác thực
 *    và giữ nguyên tập API đã công bố cho đến khi T029 hoàn thiện lớp xác thực.
 * 2. Ngay cả khi bật trong môi trường kiểm thử/phát triển, Controller luôn lấy danh tính từ CurrentAccountProvider
 *    (không nhận userId từ client, không hardcode tài khoản); nếu chưa xác thực luôn trả HTTP 401 Unauthorized.
 */
@RestController
@RequestMapping("/api/v1/me/preferences")
@ConditionalOnProperty(name = "app.api.preferences.enabled", havingValue = "true")
@Tag(name = "LANG", description = "Tùy chọn ngôn ngữ song ngữ (VI/JA) và múi giờ IANA (FR-LANG-001)")
public class PreferenceController {

    private final PreferenceUseCase preferenceUseCase;
    private final CurrentAccountProvider currentAccountProvider;

    public PreferenceController(
            PreferenceUseCase preferenceUseCase,
            CurrentAccountProvider currentAccountProvider
    ) {
        this.preferenceUseCase = preferenceUseCase;
        this.currentAccountProvider = currentAccountProvider;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "aux_005",
            summary = "Đọc bộ tùy chọn đã lưu",
            description = "Yêu cầu tài khoản đã xác minh (T029). Đọc riêng 4 tùy chọn uiLang, taskLang, feedbackLang và zone cùng ETag phiên bản."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Đọc bộ tùy chọn đã lưu thành công",
                    headers = @Header(name = HttpHeaders.ETAG, description = "ETag phiên bản hiện tại (ví dụ \"v1\")"),
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = PreferencesResponse.class))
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
                    description = "Chưa có bộ tùy chọn đã lưu cho tài khoản",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<PreferencesResponse> getPreferences() {
        UUID ownerId = requireAuthenticatedOwnerId();
        PreferencesResult result = preferenceUseCase.getPreferences(ownerId);
        return ResponseEntity.ok()
                .header(HttpHeaders.ETAG, result.etag())
                .body(result.body());
    }

    @PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            operationId = "api_010",
            summary = "Đổi ngôn ngữ và múi giờ",
            description = "Yêu cầu tài khoản đã xác minh (T029). Lưu 4 tùy chọn độc lập (vi/ja và múi giờ IANA) với Idempotency-Key (16-128 ký tự) và điều kiện phiên bản If-Match hoặc If-None-Match: *."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "Cập nhật bộ tùy chọn thành công",
                    headers = @Header(name = HttpHeaders.ETAG, description = "ETag phiên bản mới (ví dụ \"v2\")"),
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = PreferencesResponse.class))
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
                    description = "Dữ liệu không đáp ứng điều kiện nghiệp vụ (vi/ja hoặc IANA zone)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<PreferencesResponse> updatePreferences(
            @Parameter(description = "Khóa chống trùng lặp 16-128 ký tự (bắt buộc)", required = true)
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "ETag bản gốc khi sửa tài nguyên đã tồn tại (ví dụ \"v1\")")
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @Parameter(description = "Dùng giá trị * khi PUT tạo lần đầu; chỉ gửi một trong hai điều kiện")
            @RequestHeader(name = HttpHeaders.IF_NONE_MATCH, required = false) String ifNoneMatch,
            @RequestBody UpdatePreferencesRequest request
    ) {
        UUID ownerId = requireAuthenticatedOwnerId();
        PreferencesResult result = preferenceUseCase.updatePreferences(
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
