package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Thông tin tóm tắt một phiên bản hồ sơ bất biến")
public record ProfileVersionSummary(
        UUID profileVersionId,
        int revision,
        UUID parentId,
        UUID targetId,
        boolean current,
        Instant createdAt
) {
}
