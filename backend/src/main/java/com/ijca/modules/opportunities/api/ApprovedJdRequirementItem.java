package com.ijca.modules.opportunities.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * Một dòng yêu cầu đã chốt trong phiên bản JD mới (T008), kèm liên kết dòng nguồn sourceRequirementId.
 */
@Schema(description = "Yêu cầu đã duyệt trong phiên bản JD mới kèm tọa độ đoạn nguồn")
public record ApprovedJdRequirementItem(
        UUID id,
        UUID sourceRequirementId,
        int seq,
        @Schema(allowableValues = {"MUST", "PREFERRED", "UNCLEAR"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String category,
        String text,
        String quote,
        Integer startOffset,
        Integer endOffset,
        String skillCode,
        boolean draft
) {
}
