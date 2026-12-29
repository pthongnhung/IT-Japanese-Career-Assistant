package com.ijca.modules.documents.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/**
 * Một mục tóm tắt CV trong danh sách AUX-009 (GET /api/v1/cvs).
 */
@Schema(description = "Thông tin tóm tắt một CV thuộc chủ sở hữu")
public record CvListItemView(
        UUID cvId,
        UUID currentVersionId,
        int rev,
        String name,
        UUID templateId,
        String templateCode,
        String taskLang,
        UUID profileVersionId,
        UUID jdVersionId,
        UUID parentId,
        int confirmedFactCount,
        Instant createdAt,
        Instant updatedAt
) {
}
