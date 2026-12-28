package com.ijca.modules.opportunities.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Phản hồi HTTP 200 OK cho AUX-013 (PUT /api/v1/job-descriptions/{id}/requirements).
 * Trả phiên bản JD mới đã duyệt kèm danh sách yêu cầu đã chốt và bảng truy vết quyết định từng dòng.
 */
@Schema(description = "Phiên bản JD mới đã duyệt kèm danh sách yêu cầu và quyết định từng dòng (AUX-013)")
public record ApproveJdRequirementsResponse(
        UUID jdVersionId,
        UUID rootId,
        UUID parentId,
        int rev,
        String originalText,
        String sourceUrl,
        String taskLang,
        String feedbackLang,
        Instant approvedAt,
        boolean draft,
        List<ApprovedJdRequirementItem> requirements,
        List<JdRequirementDecisionView> decisions,
        int confirmedCount,
        int editedCount,
        int removedCount,
        int addedCount
) {
}
