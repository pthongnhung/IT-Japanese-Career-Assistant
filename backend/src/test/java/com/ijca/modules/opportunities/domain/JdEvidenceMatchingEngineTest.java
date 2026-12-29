package com.ijca.modules.opportunities.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.CandidateEvidenceInput;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.CertEvidenceInput;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.EvaluationSummary;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.FactEvidenceInput;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.ProjectEvidenceInput;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * Kiểm thử đơn vị thuần miền cho bộ máy đối chiếu năng lực T009 (FR-JD-002, BR-007, BR-014, TC-051, TC-052).
 */
class JdEvidenceMatchingEngineTest {

    private final UUID ownerId = UUID.randomUUID();
    private final UUID jdVersionId = UUID.randomUUID();

    private JdRequirement req(int seq, JdRequirementCategory category, String criterion, String quote, String skillCode) {
        return new JdRequirement(
                UUID.randomUUID(),
                ownerId,
                jdVersionId,
                seq,
                category,
                criterion,
                quote,
                quote.isEmpty() ? null : 0,
                quote.isEmpty() ? null : quote.length(),
                skillCode,
                false,
                null,
                Instant.now()
        );
    }

    @Test
    void tc051_javaMustMetAndSqlPreferredPartialSelectOnly_shouldReturn2Point5Over3And83Point3333AndUnchangedByUnclear() {
        UUID javaFactId = UUID.randomUUID();
        UUID sqlFactId = UUID.randomUUID();
        CandidateEvidenceInput candidate = new CandidateEvidenceInput(
                "N4",
                List.of(),
                List.of(),
                List.of(),
                List.of(
                        new FactEvidenceInput(javaFactId, "SKILL", "java-core", "{\"name\":\"Java\",\"detail\":\"Java 21 OOP\"}", "SELF_DECLARED", "manual:skills", true),
                        new FactEvidenceInput(sqlFactId, "SKILL", "sql-basic", "{\"name\":\"SQL\",\"detail\":\"Viết truy vấn SELECT cơ bản\"}", "SELF_DECLARED", "manual:skills", true)
                )
        );

        JdRequirement javaMust = req(1, JdRequirementCategory.MUST, "Yêu cầu bắt buộc Java", "Javaの基礎知識は必須です", "JAVA");
        JdRequirement sqlPref = req(2, JdRequirementCategory.PREFERRED, "Ưu tiên SQL (SELECT và JOIN)", "SQLのSELECTとJOINを歓迎します", "SQL");

        EvaluationSummary tc051 = JdEvidenceMatchingEngine.evaluate(List.of(javaMust, sqlPref), candidate, "vi");

        assertThat(tc051.ruleVersion()).isEqualTo(JdEvidenceMatchingEngine.RULE_VERSION);
        assertThat(tc051.numerator()).isEqualByComparingTo("2.5000");
        assertThat(tc051.denominator()).isEqualByComparingTo("3.0000");
        assertThat(tc051.score()).isEqualByComparingTo("83.3333");

        var sqlItem = tc051.items().stream().filter(i -> i.jdRequirementId().equals(sqlPref.getId())).findFirst().orElseThrow();
        assertThat(sqlItem.status()).isEqualTo(JdMatchStatus.PARTIAL);
        assertThat(sqlItem.fulfillment()).isEqualByComparingTo("0.50");
        assertThat(sqlItem.matchedPart()).contains("SELECT");
        assertThat(sqlItem.missingPart()).contains("JOIN");
        assertThat(sqlItem.evidences()).extracting(JdEvidenceMatchingEngine.EvidenceCitation::sourceId)
                .containsExactly(sqlFactId);

        // Thêm 1 mục UNCLEAR vào TC-051 -> KHÔNG được làm thay đổi tử số, mẫu số hay tỷ lệ 83.3333
        JdRequirement unclear = req(3, JdRequirementCategory.UNCLEAR, "Mức tiếng Nhật: Chưa rõ", "", "JAPANESE_LEVEL");
        EvaluationSummary withUnclear = JdEvidenceMatchingEngine.evaluate(
                List.of(javaMust, sqlPref, unclear), candidate, "vi"
        );
        assertThat(withUnclear.numerator()).isEqualByComparingTo("2.5000");
        assertThat(withUnclear.denominator()).isEqualByComparingTo("3.0000");
        assertThat(withUnclear.score()).isEqualByComparingTo("83.3333");
        var unclearItem = withUnclear.items().stream().filter(i -> i.jdRequirementId().equals(unclear.getId())).findFirst().orElseThrow();
        assertThat(unclearItem.status()).isEqualTo(JdMatchStatus.UNCLEAR);
        assertThat(unclearItem.fulfillment()).isNull();
        assertThat(unclearItem.weight()).isEqualByComparingTo("0.00");
        assertThat(unclearItem.verificationQuestion()).isNotBlank();
    }

    @Test
    void tc052_onlyUnclearOrEmptyList_shouldReturnNullScoreAndNeverZeroPercent_whileClearMissingReturnsZero() {
        CandidateEvidenceInput emptyCandidate = new CandidateEvidenceInput(
                "N4", List.of(), List.of(), List.of(), List.of()
        );

        JdRequirement unclearOnly = req(1, JdRequirementCategory.UNCLEAR, "Mức tiếng Nhật chưa rõ", "", null);
        EvaluationSummary onlyUnclearRes = JdEvidenceMatchingEngine.evaluate(List.of(unclearOnly), emptyCandidate, "vi");
        assertThat(onlyUnclearRes.numerator()).isEqualByComparingTo("0");
        assertThat(onlyUnclearRes.denominator()).isEqualByComparingTo("0");
        assertThat(onlyUnclearRes.score()).isNull();
        assertThat(onlyUnclearRes.items().get(0).verificationQuestion()).isNotBlank();

        EvaluationSummary emptyRes = JdEvidenceMatchingEngine.evaluate(List.of(), emptyCandidate, "vi");
        assertThat(emptyRes.denominator()).isEqualByComparingTo("0");
        assertThat(emptyRes.score()).isNull();

        JdRequirement clearMissing = req(1, JdRequirementCategory.MUST, "Bắt buộc Docker", "Docker必須", "DOCKER");
        EvaluationSummary missingRes = JdEvidenceMatchingEngine.evaluate(List.of(clearMissing), emptyCandidate, "vi");
        assertThat(missingRes.numerator()).isEqualByComparingTo("0");
        assertThat(missingRes.denominator()).isEqualByComparingTo("2");
        assertThat(missingRes.score()).isEqualByComparingTo("0.0000");
        assertThat(missingRes.items().get(0).status()).isEqualTo(JdMatchStatus.MISSING_EVIDENCE);
    }

    @Test
    void shouldNeverInferSqlFromPostgresOrJavaFromJavaScriptOrTechListOrProjectAsWorkOrAwaitingJlptAsPassed() {
        CandidateEvidenceInput candidate = new CandidateEvidenceInput(
                "N2", // Mục tiêu tự khai N2 -> không được biến thành đã đỗ JLPT N2
                List.of(new ProjectEvidenceInput(
                        UUID.randomUUID(), "acad-1", "Course Portal", "ACADEMIC",
                        "Xây dựng API với JavaScript và PostgreSQL", null,
                        List.of("Docker", "Java"), true, "project:acad-1"
                )),
                List.of(),
                List.of(new CertEvidenceInput(
                        UUID.randomUUID(), "JLPT", "N3", "AWAITING_RESULT", true, "manual:certs"
                )),
                List.of(
                        new FactEvidenceInput(UUID.randomUUID(), "SKILL", "pg-skill", "{\"name\":\"PostgreSQL\"}", "SELF_DECLARED", "manual:skills", true),
                        new FactEvidenceInput(UUID.randomUUID(), "SKILL", "js-skill", "{\"name\":\"JavaScript\"}", "SELF_DECLARED", "manual:skills", true),
                        new FactEvidenceInput(UUID.randomUUID(), "SKILL", "python-unconfirmed", "{\"name\":\"Python\"}", "GITHUB", "github:repo", false),
                        new FactEvidenceInput(UUID.randomUUID(), "TECHNOLOGY", "aws-tech", "{\"name\":\"AWS\"}", "GITHUB", "github:repo", true)
                )
        );

        JdRequirement sqlReq = req(1, JdRequirementCategory.MUST, "SQL bắt buộc", "SQL必須", "SQL");
        JdRequirement javaReq = req(2, JdRequirementCategory.MUST, "Java bắt buộc", "Java必須", "JAVA");
        JdRequirement workReq = req(3, JdRequirementCategory.MUST, "Kinh nghiệm làm việc thực tế 1 năm", "実務経験1年以上必須", null);
        JdRequirement n3Req = req(4, JdRequirementCategory.PREFERRED, "JLPT N3", "JLPT N3歓迎", "JLPT_N3");
        JdRequirement n2Req = req(5, JdRequirementCategory.PREFERRED, "JLPT N2", "JLPT N2歓迎", "JLPT_N2");
        JdRequirement awsReq = req(6, JdRequirementCategory.PREFERRED, "AWS ưu tiên", "AWS歓迎", "AWS");
        JdRequirement pyReq = req(7, JdRequirementCategory.PREFERRED, "Python ưu tiên", "Python歓迎", "JAVA"); // skillCode cố tình cũ/sai

        EvaluationSummary res = JdEvidenceMatchingEngine.evaluate(
                List.of(sqlReq, javaReq, workReq, n3Req, n2Req, awsReq, pyReq),
                candidate,
                "vi"
        );

        // Tất cả đều 0 điểm -> tổng score = 0.0000
        assertThat(res.numerator()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(res.score()).isEqualByComparingTo("0.0000");

        assertThat(findStatus(res, sqlReq.getId())).isEqualTo(JdMatchStatus.MISSING_EVIDENCE);
        // Java nằm trong project.technologies (chưa xác nhận) -> NEEDS_VERIFICATION (không phải MET, và JavaScript không khớp Java!)
        assertThat(findStatus(res, javaReq.getId())).isEqualTo(JdMatchStatus.NEEDS_VERIFICATION);
        // Dự án học tập KHÔNG biến thành WORK_EXPERIENCE
        assertThat(findStatus(res, workReq.getId())).isEqualTo(JdMatchStatus.MISSING_EVIDENCE);
        // N3 đang AWAITING_RESULT -> NEEDS_VERIFICATION (không phải MET)
        assertThat(findStatus(res, n3Req.getId())).isEqualTo(JdMatchStatus.NEEDS_VERIFICATION);
        // N2 tự khai trong target -> MISSING_EVIDENCE (không phải MET)
        assertThat(findStatus(res, n2Req.getId())).isEqualTo(JdMatchStatus.MISSING_EVIDENCE);
        // AWS chỉ ở TECHNOLOGY -> NEEDS_VERIFICATION (không phải MET)
        assertThat(findStatus(res, awsReq.getId())).isEqualTo(JdMatchStatus.NEEDS_VERIFICATION);
        // Python unconfirmed (dù skillCode cũ là JAVA) -> đánh giá đúng theo nội dung sau sửa là Python -> NEEDS_VERIFICATION
        assertThat(findStatus(res, pyReq.getId())).isEqualTo(JdMatchStatus.NEEDS_VERIFICATION);
    }

    private static JdMatchStatus findStatus(EvaluationSummary summary, UUID reqId) {
        return summary.items().stream()
                .filter(i -> i.jdRequirementId().equals(reqId))
                .findFirst()
                .orElseThrow()
                .status();
    }
}
