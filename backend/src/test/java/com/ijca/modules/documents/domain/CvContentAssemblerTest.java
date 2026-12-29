package com.ijca.modules.documents.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.ijca.modules.documents.domain.CvContentAssembler.AssembledCvContent;
import com.ijca.modules.documents.domain.CvContentAssembler.CertificationSource;
import com.ijca.modules.documents.domain.CvContentAssembler.FactSource;
import com.ijca.modules.documents.domain.CvContentAssembler.JdContextInput;
import com.ijca.modules.documents.domain.CvContentAssembler.ProfileSourceInput;
import com.ijca.modules.documents.domain.CvContentAssembler.ProjectSource;
import com.ijca.modules.documents.domain.CvContentAssembler.WorkExperienceSource;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Kiểm thử đơn vị thuần miền cho CvContentAssembler (T010, BR-007, BR-031, TC-023, TC-024).
 */
class CvContentAssemblerTest {

    @Test
    void assemble_includesOnlyConfirmedEvidenceAndSeparatesProjectsFromWorkAndPendingCerts() {
        UUID profileVersionId = UUID.randomUUID();
        UUID jdVersionId = UUID.randomUUID();

        ProfileSourceInput profile = new ProfileSourceInput(
                profileVersionId,
                2,
                List.of(
                        new ProjectSource(
                                UUID.randomUUID(),
                                "proj-lms",
                                "Hệ thống quản lý học tập",
                                "ACADEMIC",
                                4,
                                "Backend Developer",
                                "Thiết kế API REST bằng Java Spring Boot và PostgreSQL",
                                "Hoàn thành 12 endpoint CRUD đạt 90% phủ kiểm thử",
                                "https://github.com/demo-student/lms-backend",
                                "2025-09",
                                "2025-12",
                                true,
                                "project:proj-lms"
                        ),
                        new ProjectSource(
                                UUID.randomUUID(),
                                "proj-unconfirmed",
                                "Dự án chưa xác nhận",
                                "PERSONAL",
                                1,
                                "Developer",
                                "Chưa xác nhận",
                                null,
                                null,
                                "2025-01",
                                "2025-02",
                                false,
                                "project:proj-unconfirmed"
                        )
                ),
                List.of(
                        new WorkExperienceSource(
                                UUID.randomUUID(),
                                "Công ty mẫu chưa xác nhận",
                                "Intern",
                                "2025-06",
                                "2025-08",
                                "Chưa được ứng viên xác nhận",
                                null,
                                false,
                                "manual"
                        )
                ),
                List.of(
                        new CertificationSource(
                                UUID.randomUUID(),
                                "JLPT",
                                "N3",
                                "AWAITING_RESULT",
                                "JEES",
                                "2025-12",
                                null,
                                true,
                                "manual"
                        ),
                        new CertificationSource(
                                UUID.randomUUID(),
                                "FE",
                                "Fundamental",
                                "PLANNED",
                                "IPA",
                                "2026-10",
                                null,
                                true,
                                "manual"
                        ),
                        new CertificationSource(
                                UUID.randomUUID(),
                                "TOEIC",
                                "780",
                                "ACHIEVED",
                                "ETS",
                                "2025-05",
                                "https://example.invalid/toeic",
                                true,
                                "manual"
                        )
                ),
                List.of(
                        new FactSource(UUID.randomUUID(), "SKILL", "skill.java", "Java 21, Spring Boot", "MANUAL", "manual", true),
                        new FactSource(UUID.randomUUID(), "SKILL", "skill.rust", "Rust (chưa xác nhận)", "CV_UPLOAD", "cv:p1", false),
                        new FactSource(UUID.randomUUID(), "TECHNOLOGY", "tech.docker", "Docker", "GITHUB", "github:repo1", true),
                        new FactSource(UUID.randomUUID(), "PROJECT", "proj-lms", "Duplicate wrapper", "MANUAL", "project:proj-lms", true)
                )
        );

        JdContextInput jd = new JdContextInput(
                jdVersionId,
                2,
                true,
                "https://careers.example.invalid/java-backend",
                List.of("MUST: Java / Spring Boot", "PREFERRED: PostgreSQL")
        );

        AssembledCvContent assembled = CvContentAssembler.assemble("vi", "it-standard-bilingual-v1", profile, jd);

        // Chỉ giữ dự án đã xác nhận, tuyệt đối không đẩy sang kinh nghiệm đi làm
        assertThat(assembled.projects()).hasSize(1);
        assertThat(assembled.projects().get(0).projectKey()).isEqualTo("proj-lms");
        assertThat(assembled.workExperiences()).isEmpty();

        // Chỉ giữ chứng chỉ ACHIEVED đã xác nhận (loại AWAITING_RESULT và PLANNED)
        assertThat(assembled.achievedCertifications()).hasSize(1);
        assertThat(assembled.achievedCertifications().get(0).name()).isEqualTo("TOEIC");
        assertThat(assembled.excludedPendingCertificationCount()).isEqualTo(2);

        // Chỉ giữ fact SKILL đã xác nhận (loại unconfirmed SKILL & TECHNOLOGY)
        assertThat(assembled.confirmedFacts()).hasSize(1);
        assertThat(assembled.confirmedFacts().get(0).factKey()).isEqualTo("skill.java");
        assertThat(assembled.excludedUnconfirmedCount()).isEqualTo(4); // unconfirmed project + unconfirmed work + unconfirmed skill + TECHNOLOGY

        assertThat(assembled.totalConfirmedEvidenceCount()).isEqualTo(3);
        assertThat(assembled.jdVersionId()).isEqualTo(jdVersionId);
        assertThat(assembled.jdRequirementSummaries()).containsExactly("MUST: Java / Spring Boot", "PREFERRED: PostgreSQL");
    }

    @Test
    void assemble_returnsZeroTotalWhenNothingConfirmed() {
        ProfileSourceInput emptyConfirmed = new ProfileSourceInput(
                UUID.randomUUID(),
                1,
                List.of(),
                List.of(),
                List.of(new CertificationSource(
                        UUID.randomUUID(), "JLPT", "N3", "AWAITING_RESULT", "JEES", "2025-12", null, true, "manual"
                )),
                List.of(new FactSource(UUID.randomUUID(), "SKILL", "skill.java", "Java", "MANUAL", "manual", false))
        );

        AssembledCvContent assembled = CvContentAssembler.assemble("ja", "rirekisho-jp-v1", emptyConfirmed, null);

        assertThat(assembled.totalConfirmedEvidenceCount()).isZero();
        assertThat(assembled.excludedPendingCertificationCount()).isEqualTo(1);
        assertThat(assembled.excludedUnconfirmedCount()).isEqualTo(1);
    }

    @Test
    void countCodePoints_handlesVietnameseJapaneseAndEmojiCorrectly() {
        assertThat(CvContentAssembler.countCodePoints("履歴書・バックエンド")).isEqualTo(10);
        assertThat(CvContentAssembler.countCodePoints("CV Java Việt Nam 🚀")).isEqualTo(18);
        assertThat(CvContentAssembler.countCodePoints("")).isZero();
        assertThat(CvContentAssembler.countCodePoints(null)).isZero();
    }
}
