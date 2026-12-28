package com.ijca.modules.opportunities.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(description = "Kết quả trích xuất nháp của một phiên bản JD (kèm nguyên văn nguồn)")
public record JdExtractionResultView(
        UUID jdVersionId,
        UUID rootId,
        int revision,
        String originalText,
        String sourceUrl,
        String taskLang,
        String feedbackLang,
        Instant approvedAt,
        boolean draft,
        List<JdRequirementItem> requirements
) {
}
