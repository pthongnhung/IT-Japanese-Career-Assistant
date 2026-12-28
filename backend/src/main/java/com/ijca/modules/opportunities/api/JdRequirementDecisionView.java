package com.ijca.modules.opportunities.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

/**
 * Lịch sử quyết định duyệt của từng dòng (CONFIRMED / EDITED / REMOVED / ADDED) theo phiên bản và ID nguồn.
 */
@Schema(description = "Quyết định duyệt từng dòng theo phiên bản và ID nguồn")
public record JdRequirementDecisionView(
        UUID id,
        int seq,
        @Schema(allowableValues = {"CONFIRMED", "EDITED", "REMOVED", "ADDED"})
        String decision,
        UUID sourceRequirementId,
        UUID targetRequirementId
) {
}
