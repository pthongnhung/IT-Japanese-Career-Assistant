package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Phản hồi HTTP 200 của AUX-006 (GET /api/v1/me/profile):
 * Mở hồ sơ hiện hành, mục tiêu hiện hành, dự án tách biệt kinh nghiệm làm việc,
 * chứng chỉ phân tách trạng thái và dữ kiện đã đạt (TC-023, TC-024).
 */
@Schema(description = "Hồ sơ nghề nghiệp và mục tiêu hiện hành của chủ tài khoản (AUX-006)")
public record ProfileStateResponse(
        UUID profileVersionId,
        int revision,
        UUID parentId,
        Instant updatedAt,
        ActiveCareerTargetView target,
        List<ProfileProjectItem> projects,
        List<ProfileWorkExperienceItem> workExperiences,
        List<ProfileCertificationItem> certifications,
        List<ProfileCertificationItem> achievedCertifications,
        List<ProfileFactItem> achievedFacts,
        List<ProfileFactItem> sections,
        List<ProfileConfirmationItem> itemsNeedingConfirmation,
        List<ProfileContradictionItem> contradictions,
        List<ProfileVersionSummary> versions
) {
}
