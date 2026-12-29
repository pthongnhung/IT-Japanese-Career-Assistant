package com.ijca.modules.opportunities.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "Dẫn chứng nguồn hồ sơ gắn với từng dòng đối chiếu (BR-007)")
public record MatchEvidenceView(
        UUID sourceId,
        String sourceType,
        String field,
        String label,
        String locator,
        boolean confirmed,
        String status
) {
}
