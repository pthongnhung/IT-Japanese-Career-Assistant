package com.ijca.modules.opportunities.api;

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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST Controller cho T007 & T008 (FR-JD-001, UC-010):
 * - API-025: POST /api/v1/job-descriptions (202 Accepted với jdVersionId & jobId)
 * - API-015: GET /api/v1/jobs/{id} (thăm dò trạng thái và nhận kết quả nháp, cô lập chủ sở hữu 404 theo BR-004)
 * - AUX-013: PUT /api/v1/job-descriptions/{id}/requirements (200 OK tạo phiên bản JD mới đã duyệt, lưu quyết định từng dòng)
 *
 * Mặc định TẮT qua app.api.job-descriptions.enabled=false trước khi có JWT Authentication (T029)
 * và dịch vụ ai_job dùng chung (assistant module).
 */
@RestController
@RequestMapping("/api/v1")
@ConditionalOnProperty(name = "app.api.job-descriptions.enabled", havingValue = "true")
public class JobDescriptionController {

    private final JobDescriptionUseCase jobDescriptionUseCase;
    private final CurrentAccountProvider currentAccountProvider;

    public JobDescriptionController(
            JobDescriptionUseCase jobDescriptionUseCase,
            CurrentAccountProvider currentAccountProvider
    ) {
        this.jobDescriptionUseCase = jobDescriptionUseCase;
        this.currentAccountProvider = currentAccountProvider;
    }

    @PostMapping(
            path = "/job-descriptions",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Tag(name = "JD", description = "Phân tích và duyệt yêu cầu tin tuyển dụng (FR-JD-001)")
    @Operation(
            operationId = "api_025",
            summary = "Trích xuất yêu cầu từ JD",
            description = "Yêu cầu tài khoản đã xác minh, đủ mục tiêu (BR-005) và xác nhận quyền sử dụng nội dung (BR-006/BR-018). Lưu nguyên văn 50–30.000 ký tự và trả 202 Accepted với jdVersionId, jobId."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "202",
                    description = "202 Accepted — đã lưu JD gốc và xếp hàng trích xuất nháp",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = CreateJobDescriptionResponse.class))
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
                    description = "Tài khoản chưa xác minh hoặc thiếu quyền sử dụng nội dung (BR-006/BR-018)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Xung đột Idempotency-Key với nội dung khác",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "Dữ liệu không đạt yêu cầu (độ dài 50–30.000, URL HTTPS, ngôn ngữ, trường lạ hoặc thiếu mục tiêu BR-005)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<CreateJobDescriptionResponse> submitJobDescription(
            @Parameter(description = "Khóa chống trùng lặp 16–128 ký tự (bắt buộc)", required = true)
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody CreateJobDescriptionRequest request
    ) {
        UUID ownerId = requireAuthenticatedOwnerId();
        CreateJobDescriptionResponse response = jobDescriptionUseCase.submitJobDescription(
                ownerId,
                request,
                idempotencyKey
        );
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @GetMapping(path = "/jobs/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
    @Tag(name = "AI", description = "Thăm dò tác vụ trích xuất JD theo hợp đồng API-015 (mô phỏng DEV/test trước khi có dịch vụ chung)")
    @Operation(
            operationId = "api_015",
            summary = "Xem tiến độ và kết quả",
            description = "Yêu cầu tài khoản đã xác minh. Trả trạng thái và kết quả trích xuất nháp của tác vụ; khác chủ hoặc không tồn tại trả 404 (BR-004)."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "200 OK — trạng thái và kết quả tác vụ",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = JobStatusResponse.class))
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
                    description = "Không tìm thấy tác vụ trong phạm vi chủ sở hữu (BR-004)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<JobStatusResponse> getJobStatus(@PathVariable("id") UUID jobId) {
        UUID ownerId = requireAuthenticatedOwnerId();
        return ResponseEntity.ok(jobDescriptionUseCase.getExtractionJobStatus(ownerId, jobId));
    }

    @PutMapping(
            path = "/job-descriptions/{id}/requirements",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Tag(name = "JD", description = "Phân tích và duyệt yêu cầu tin tuyển dụng (FR-JD-001)")
    @Operation(
            operationId = "aux_013",
            summary = "Duyệt danh sách yêu cầu đã chỉnh, tạo phiên bản mới",
            description = "Tài khoản đã xác minh, đủ mục tiêu (BR-005) và quyền nội dung (BR-006/BR-018). Nhận danh sách yêu cầu đã xác nhận (0–100 dòng, schema Requirement), đối chiếu trích dẫn nguyên văn với JD gốc, tạo phiên bản mới bất biến (rev+1, approvedAt) và lưu quyết định từng dòng."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "200",
                    description = "200 OK — đã chốt phiên bản JD mới kèm quyết định từng dòng",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ApproveJdRequirementsResponse.class))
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
                    description = "Tài khoản chưa xác minh hoặc thiếu quyền sử dụng nội dung (BR-006/BR-018)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Không tìm thấy phiên bản JD hoặc ID dòng yêu cầu trong phạm vi chủ sở hữu (BR-004)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Xung đột phiên bản gốc đã cũ hoặc xung đột Idempotency-Key với nội dung khác",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "412",
                    description = "Sai ETag phiên bản kỳ vọng khi client gửi kèm If-Match (BR-030)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "Dữ liệu không đạt yêu cầu (0–100 dòng, schema Requirement, ID trùng/sai phiên bản, trích dẫn không khớp JD gốc hoặc thiếu mục tiêu BR-005)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<ApproveJdRequirementsResponse> approveRequirements(
            @Parameter(description = "ID phiên bản JD gốc (jdVersionId) đang rà soát", required = true)
            @PathVariable("id") UUID jdVersionId,
            @Parameter(description = "Khóa chống trùng lặp 16–128 ký tự (bắt buộc)", required = true)
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @Parameter(description = "ETag phiên bản kỳ vọng (tùy chọn theo BR-030, không bắt buộc theo AUX-013)", required = false)
            @RequestHeader(name = HttpHeaders.IF_MATCH, required = false) String ifMatch,
            @RequestBody ApproveJdRequirementsRequest request
    ) {
        UUID ownerId = requireAuthenticatedOwnerId();
        ApproveJdRequirementsResponse response = jobDescriptionUseCase.approveJobDescriptionRequirements(
                ownerId,
                jdVersionId,
                request,
                idempotencyKey,
                ifMatch
        );
        return ResponseEntity.ok()
                .eTag("v" + response.rev())
                .body(response);
    }

    @PostMapping(
            path = "/job-descriptions/{id}/matches",
            consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE
    )
    @Tag(name = "JD", description = "Phân tích và duyệt yêu cầu tin tuyển dụng (FR-JD-001, FR-JD-002)")
    @Operation(
            operationId = "api_026",
            summary = "Đối chiếu năng lực với yêu cầu",
            description = "Tài khoản đã xác minh, đủ quyền nội dung (BR-006/BR-018) và sở hữu mọi ID (BR-004). Đối chiếu bộ yêu cầu JD đã duyệt với đúng phiên bản hồ sơ và mục tiêu bằng quy tắc kiểm chứng được (BR-007, BR-014, BR-033). Trả 201 Created kèm matchId và phân rã từng mục."
    )
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "201 Created — matchId và phân rã từng mục",
                    content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = CreateJdMatchResponse.class))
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
                    description = "Tài khoản chưa xác minh hoặc thiếu quyền sử dụng nội dung (BR-006/BR-018)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "404",
                    description = "Không tìm thấy JD, phiên bản hồ sơ, mục tiêu hoặc ID dòng yêu cầu trong phạm vi chủ sở hữu (BR-004)",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "409",
                    description = "Xung đột Idempotency-Key với nội dung khác",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            ),
            @ApiResponse(
                    responseCode = "422",
                    description = "JD chưa duyệt (bản nháp), payload yêu cầu sai lệch/chỉnh sửa so với bản đã duyệt, trường thừa hoặc dữ liệu không hợp lệ",
                    content = @Content(mediaType = MediaType.APPLICATION_PROBLEM_JSON_VALUE, schema = @Schema(implementation = ProblemResponse.class))
            )
    })
    public ResponseEntity<CreateJdMatchResponse> createJdMatch(
            @Parameter(description = "ID phiên bản JD đã duyệt (jdVersionId)", required = true)
            @PathVariable("id") UUID jdVersionId,
            @Parameter(description = "Khóa chống trùng lặp 16–128 ký tự (bắt buộc)", required = true)
            @RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
            @RequestBody CreateJdMatchRequest request
    ) {
        UUID ownerId = requireAuthenticatedOwnerId();
        CreateJdMatchResponse response = jobDescriptionUseCase.createJdMatch(
                ownerId,
                jdVersionId,
                request,
                idempotencyKey
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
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
