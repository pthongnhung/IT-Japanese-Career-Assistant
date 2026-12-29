package com.ijca.modules.opportunities.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(description = "Kết quả đối chiếu năng lực theo bằng chứng (API-026, 201 Created)")
public record CreateJdMatchResponse(
        UUID matchId,
        UUID jdVersionId,
        UUID jdRootId,
        int jdRev,
        UUID profileVersionId,
        int profileRev,
        UUID targetId,
        int targetRev,
        String ruleVersion,
        BigDecimal numerator,
        BigDecimal denominator,
        BigDecimal score,
        boolean insufficientData,
        String insufficientDataReason,
        boolean stale,
        boolean sourceDeleted,
        boolean hidden,
        boolean rerunRequired,
        List<String> staleReasons,
        int metCount,
        int partialCount,
        int needsVerificationCount,
        int missingEvidenceCount,
        int unclearCount,
        List<MatchResultItemView> items,
        Instant createdAt
) {
}
