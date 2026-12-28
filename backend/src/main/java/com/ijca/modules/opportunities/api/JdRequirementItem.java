package com.ijca.modules.opportunities.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * Một yêu cầu nháp tách từ JD khớp OpenAPI components.schemas.Requirement kèm vị trí [startOffset, endOffset).
 */
@Schema(description = "Yêu cầu nháp trích xuất từ JD kèm câu trích nguyên văn và vị trí nguồn")
public record JdRequirementItem(
        UUID id,
        int seq,
        @Schema(allowableValues = {"MUST", "PREFERRED", "UNCLEAR"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String category,
        @Schema(description = "Nội dung yêu cầu tóm lược theo feedbackLang", requiredMode = Schema.RequiredMode.REQUIRED)
        String text,
        @Schema(description = "Câu trích nguyên văn trong originalText (rỗng nếu là mục UNCLEAR do thiếu thông tin)", requiredMode = Schema.RequiredMode.REQUIRED)
        String quote,
        Integer startOffset,
        Integer endOffset,
        String skillCode,
        boolean draft
) {
}
