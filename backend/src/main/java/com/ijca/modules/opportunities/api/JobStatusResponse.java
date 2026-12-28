package com.ijca.modules.opportunities.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * Phản hồi chuẩn OpenAPI components.schemas.Job cho API-015 (GET /api/v1/jobs/{id}).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "Trạng thái và kết quả tác vụ trích xuất JD theo hợp đồng OpenAPI Job (API-015)")
public record JobStatusResponse(
        @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
        UUID jobId,

        @Schema(allowableValues = {"QUEUED", "RUNNING", "VALIDATING", "RETRY_WAIT", "RECONCILING", "SUCCEEDED", "FAILED", "CANCELLED"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String state,

        JdExtractionResultView result,
        String errorCode,
        Integer retryAfter
) {
}
