package com.ijca.modules.opportunities.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Schema(description = "Phân rã đối chiếu từng yêu cầu JD đã duyệt (FR-JD-002, BR-007, BR-014)")
public record MatchResultItemView(
        UUID itemId,
        UUID jdRequirementId,
        int seq,
        String category,
        BigDecimal weight,
        String criterion,
        String quote,
        String status,
        BigDecimal fulfillment,
        int priorityRank,
        String reason,
        String matchedPart,
        String missingPart,
        String verificationQuestion,
        String preparationAction,
        List<MatchEvidenceView> evidences,
        boolean hiddenDueToDeletedSource
) {
}
