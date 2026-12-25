package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "Chứng chỉ phân biệt rõ trạng thái ACHIEVED, AWAITING_RESULT và PLANNED (FR-PRO-002, TC-024)")
public record ProfileCertificationItem(
        UUID id,
        String factKey,
        String name,
        String level,
        String status,
        String issuer,
        String date,
        String evidenceUrl,
        boolean confirmed,
        String locator
) {
}
