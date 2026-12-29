package com.ijca.modules.documents.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

/**
 * Ảnh chụp nội dung CV đã lắp ráp từ các dữ kiện có nguồn và đã xác nhận (BR-007, TC-023, TC-024).
 */
@Schema(description = "Nội dung CV được lắp ráp hoàn toàn từ dữ kiện đã xác nhận của hồ sơ")
public record CvContentView(
        int schemaVersion,
        String taskLang,
        String templateCode,
        UUID profileVersionId,
        int profileRev,
        UUID jdVersionId,
        Integer jdRev,
        List<String> jdRequirementSummaries,
        List<ProjectEntryView> projects,
        List<WorkExperienceEntryView> workExperiences,
        List<CertificationEntryView> achievedCertifications,
        List<FactEntryView> confirmedFacts
) {

    public record ProjectEntryView(
            UUID sourceId,
            String projectKey,
            String name,
            String projectCategory,
            int teamSize,
            String roleName,
            String contribution,
            String result,
            String evidenceUrl,
            String startDate,
            String endDate,
            String locator
    ) {
    }

    public record WorkExperienceEntryView(
            UUID sourceId,
            String company,
            String role,
            String startDate,
            String endDate,
            String description,
            String evidenceUrl,
            String locator
    ) {
    }

    public record CertificationEntryView(
            UUID sourceId,
            String name,
            String level,
            String status,
            String issuer,
            String date,
            String evidenceUrl,
            String locator
    ) {
    }

    public record FactEntryView(
            UUID sourceId,
            String field,
            String factKey,
            String value,
            String sourceType,
            String locator
    ) {
    }
}
