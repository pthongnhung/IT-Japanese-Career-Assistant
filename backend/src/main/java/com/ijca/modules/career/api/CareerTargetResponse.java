package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * DTO phản hồi HTTP 200 của API-011 (PUT /api/v1/me/target).
 * Khớp chính xác schema OpenAPI gồm targetId và revision.
 */
@Schema(description = "Kết quả lưu mục tiêu ứng tuyển")
public record CareerTargetResponse(
        @Schema(description = "UUID của phiên bản mục tiêu ứng tuyển mới tạo hoặc phát lại", example = "20000000-0000-4000-8000-000000000001", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID targetId,

        @Schema(description = "Số phiên bản (revision) mục tiêu ứng tuyển, bắt đầu từ 1", example = "1", minimum = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        int revision
) {
}
