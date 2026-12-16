package com.ijca.shared.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/**
 * Phản hồi lỗi chuẩn hóa theo schema components.schemas.Problem trong OpenAPI 3.1
 * (Content-Type: application/problem+json, SRS Chương 16 & I18N-01).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProblemResponse(
        String code,
        String messageKey,
        String traceId,
        List<String> fields,
        Boolean retryable
) {
}
