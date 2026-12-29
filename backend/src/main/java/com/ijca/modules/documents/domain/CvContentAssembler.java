package com.ijca.modules.documents.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Bộ lắp ráp nội dung CV thuần miền theo quy tắc bằng chứng (T010, FR-CV-003, BR-007, TC-023, TC-024).
 *
 * Nguyên tắc tuyệt đối (không phụ thuộc tầng api/application/infrastructure):
 * - Chỉ đưa dữ kiện có nguồn và đã được chủ hồ sơ xác nhận (confirmed == true).
 * - Không tự thêm kinh nghiệm, kỹ năng, chứng chỉ, thành tích hay số liệu không có trong hồ sơ.
 * - Tách biệt tuyệt đối dự án học tập/cá nhân/nhóm (projects) khỏi kinh nghiệm đi làm (workExperiences).
 * - Chứng chỉ AWAITING_RESULT hoặc PLANNED tuyệt đối KHÔNG xuất hiện trong achievedCertifications.
 * - Danh sách công nghệ chưa xác nhận (TECHNOLOGY / GITHUB) không biến thành kỹ năng đã xác nhận.
 */
public final class CvContentAssembler {

    private CvContentAssembler() {
    }

    public record ProjectSource(
            UUID id,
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
            boolean confirmed,
            String locator
    ) {
    }

    public record WorkExperienceSource(
            UUID id,
            String company,
            String role,
            String startDate,
            String endDate,
            String description,
            String evidenceUrl,
            boolean confirmed,
            String locator
    ) {
    }

    public record CertificationSource(
            UUID id,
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

    public record FactSource(
            UUID id,
            String field,
            String factKey,
            String value,
            String sourceType,
            String locator,
            boolean confirmed
    ) {
    }

    public record ProfileSourceInput(
            UUID profileVersionId,
            int profileRev,
            List<ProjectSource> projects,
            List<WorkExperienceSource> workExperiences,
            List<CertificationSource> certifications,
            List<FactSource> facts
    ) {
    }

    public record JdContextInput(
            UUID jdVersionId,
            int jdRev,
            boolean approved,
            String sourceUrl,
            List<String> requirementSummaries
    ) {
    }

    public record AssembledProject(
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

    public record AssembledWorkExperience(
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

    public record AssembledCertification(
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

    public record AssembledFact(
            UUID sourceId,
            String field,
            String factKey,
            String value,
            String sourceType,
            String locator
    ) {
    }

    public record AssembledCvContent(
            int schemaVersion,
            String taskLang,
            String templateCode,
            UUID profileVersionId,
            int profileRev,
            UUID jdVersionId,
            Integer jdRev,
            List<String> jdRequirementSummaries,
            List<AssembledProject> projects,
            List<AssembledWorkExperience> workExperiences,
            List<AssembledCertification> achievedCertifications,
            List<AssembledFact> confirmedFacts,
            int excludedUnconfirmedCount,
            int excludedPendingCertificationCount
    ) {
        public int totalConfirmedEvidenceCount() {
            return projects.size()
                    + workExperiences.size()
                    + achievedCertifications.size()
                    + confirmedFacts.size();
        }
    }

    public static AssembledCvContent assemble(
            String taskLang,
            String templateCode,
            ProfileSourceInput profile,
            JdContextInput jdContext
    ) {
        List<AssembledProject> confirmedProjects = new ArrayList<>();
        List<AssembledWorkExperience> confirmedWork = new ArrayList<>();
        List<AssembledCertification> achievedCerts = new ArrayList<>();
        List<AssembledFact> confirmedFacts = new ArrayList<>();
        int excludedUnconfirmed = 0;
        int excludedPendingCerts = 0;

        for (ProjectSource p : profile.projects()) {
            if (!p.confirmed()) {
                excludedUnconfirmed++;
                continue;
            }
            // Dự án học tập/cá nhân/nhóm luôn nằm ở mục projects, KHÔNG biến thành workExperiences
            confirmedProjects.add(new AssembledProject(
                    p.id(),
                    p.projectKey(),
                    p.name(),
                    p.projectCategory(),
                    p.teamSize(),
                    p.roleName(),
                    p.contribution(),
                    p.result(),
                    p.evidenceUrl(),
                    p.startDate(),
                    p.endDate(),
                    p.locator() != null ? p.locator() : "project:" + p.projectKey()
            ));
        }

        for (WorkExperienceSource w : profile.workExperiences()) {
            if (!w.confirmed()) {
                excludedUnconfirmed++;
                continue;
            }
            confirmedWork.add(new AssembledWorkExperience(
                    w.id(),
                    w.company(),
                    w.role(),
                    w.startDate(),
                    w.endDate(),
                    w.description(),
                    w.evidenceUrl(),
                    w.locator() != null ? w.locator() : "manual"
            ));
        }

        for (CertificationSource c : profile.certifications()) {
            if (!c.confirmed()) {
                excludedUnconfirmed++;
                continue;
            }
            // TC-024 & BR-007: Chỉ chứng chỉ ACHIEVED đã xác nhận mới vào CV (loại AWAITING_RESULT / PLANNED)
            if (!"ACHIEVED".equalsIgnoreCase(c.status())) {
                excludedPendingCerts++;
                continue;
            }
            achievedCerts.add(new AssembledCertification(
                    c.id(),
                    c.name(),
                    c.level(),
                    "ACHIEVED",
                    c.issuer(),
                    c.date(),
                    c.evidenceUrl(),
                    c.locator() != null ? c.locator() : "manual"
            ));
        }

        for (FactSource f : profile.facts()) {
            String field = f.field() != null ? f.field().trim().toUpperCase(Locale.ROOT) : "";
            if ("PROJECT".equals(field) || "WORK_EXPERIENCE".equals(field) || "CERTIFICATION".equals(field)) {
                continue;
            }
            if (!f.confirmed()) {
                excludedUnconfirmed++;
                continue;
            }
            // BR-031: Không suy kỹ năng cá nhân từ danh sách công nghệ TECHNOLOGY chưa xác nhận kỹ năng
            if ("TECHNOLOGY".equals(field)) {
                excludedUnconfirmed++;
                continue;
            }
            confirmedFacts.add(new AssembledFact(
                    f.id(),
                    field,
                    f.factKey(),
                    f.value(),
                    f.sourceType(),
                    f.locator()
            ));
        }

        return new AssembledCvContent(
                1,
                taskLang,
                templateCode,
                profile.profileVersionId(),
                profile.profileRev(),
                jdContext != null ? jdContext.jdVersionId() : null,
                jdContext != null ? jdContext.jdRev() : null,
                jdContext != null ? List.copyOf(jdContext.requirementSummaries()) : List.of(),
                List.copyOf(confirmedProjects),
                List.copyOf(confirmedWork),
                List.copyOf(achievedCerts),
                List.copyOf(confirmedFacts),
                excludedUnconfirmed,
                excludedPendingCerts
        );
    }

    public static int countCodePoints(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return text.codePointCount(0, text.length());
    }
}
