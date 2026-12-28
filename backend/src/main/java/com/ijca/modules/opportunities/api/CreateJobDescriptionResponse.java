package com.ijca.modules.opportunities.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * Phản hồi HTTP 202 Accepted của API-025 (POST /api/v1/job-descriptions).
 * Chỉ xác nhận đã lưu bản gốc và đưa tác vụ vào hàng đợi — chưa cam kết đã phân tích xong.
 */
@Schema(description = "Phản hồi tiếp nhận trích xuất JD (HTTP 202 Accepted)")
public record CreateJobDescriptionResponse(
        @Schema(description = "UUID phiên bản JD nguyên văn vừa lưu", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID jdVersionId,

        @Schema(description = "UUID tác vụ trích xuất để thăm dò qua GET /api/v1/jobs/{id}", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID jobId
) {
}
