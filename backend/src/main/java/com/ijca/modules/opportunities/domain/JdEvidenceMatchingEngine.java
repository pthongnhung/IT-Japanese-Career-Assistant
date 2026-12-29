package com.ijca.modules.opportunities.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bộ máy đối chiếu năng lực theo bằng chứng bằng quy tắc xác định (T009, FR-JD-002, BR-007, BR-014, TC-051, TC-052).
 *
 * Nguyên tắc bất biến:
 * - Không gọi AI, không suy diễn từ danh sách công nghệ (TECHNOLOGY / project.technologies).
 * - Không biến dự án học tập/cá nhân/nhóm thành kinh nghiệm đi làm (WORK_EXPERIENCE).
 * - Không biến chứng chỉ AWAITING_RESULT / PLANNED hoặc trình độ tự khai ở mục tiêu thành đã đỗ.
 * - Không tự suy SQL từ PostgreSQL/MySQL; Java tách biệt hoàn toàn khỏi JavaScript.
 * - Luôn đọc trực tiếp nội dung sau sửa (category, criterion, quote), không phụ thuộc skillCode cũ hoặc trống.
 * - Trọng số: MUST = 2, PREFERRED = 1, UNCLEAR = 0 (loại khỏi cả tử và mẫu).
 * - Mức đáp ứng: MET = 1, PARTIAL = 0.5 (chỉ khi nêu rõ phần có căn cứ và phần còn thiếu),
 *   NEEDS_VERIFICATION = 0, MISSING_EVIDENCE = 0, UNCLEAR = null.
 * - Tỷ lệ = 100 * numerator / denominator (scale 4 HALF_UP); denominator == 0 -> score = null (N/A, không trả 0%).
 */
public final class JdEvidenceMatchingEngine {

    public static final String RULE_VERSION = "jd-match-v1";

    private static final BigDecimal WEIGHT_MUST = new BigDecimal("2.00");
    private static final BigDecimal WEIGHT_PREFERRED = new BigDecimal("1.00");
    private static final BigDecimal WEIGHT_UNCLEAR = new BigDecimal("0.00");

    private static final BigDecimal FULFILLMENT_MET = new BigDecimal("1.00");
    private static final BigDecimal FULFILLMENT_PARTIAL = new BigDecimal("0.50");
    private static final BigDecimal FULFILLMENT_ZERO = new BigDecimal("0.00");

    private static final Pattern JLPT_PATTERN = Pattern.compile("(?i)(?:JLPT\\s*|日本語能力試験\\s*)?(N[1-5])(?![A-Za-z0-9])");
    private static final Pattern WORK_EXPERIENCE_PATTERN = Pattern.compile(
            "(?i)(実務経験|業務経験|就業経験|kinh\\s+nghiệm\\s+(?:làm\\s+việc|đi\\s+làm|thực\\s+tế|công\\s+ty)|"
                    + "work\\s+experience|professional\\s+experience|commercial\\s+experience|\\d+\\s*(?:年以上|năm\\s+kinh\\s+nghiệm\\s+làm\\s+việc|years?\\s+of\\s+(?:work|professional)\\s+experience))"
    );

    private static final Map<String, SkillSpec> SKILL_SPECS = new LinkedHashMap<>();
    static {
        // Lưu ý biên từ chặt: JAVA không khớp JavaScript; SQL không khớp PostgreSQL/MySQL/NoSQL
        SKILL_SPECS.put("SPRING_BOOT", new SkillSpec("SPRING_BOOT", "Spring Boot", Pattern.compile("(?i)(?<![A-Za-z0-9])spring\\s*boot(?![A-Za-z0-9])")));
        SKILL_SPECS.put("JAVA", new SkillSpec("JAVA", "Java", Pattern.compile("(?i)(?<![A-Za-z0-9])java(?![A-Za-z0-9])")));
        SKILL_SPECS.put("JAVASCRIPT", new SkillSpec("JAVASCRIPT", "JavaScript", Pattern.compile("(?i)(?<![A-Za-z0-9])javascript(?![A-Za-z0-9])")));
        SKILL_SPECS.put("TYPESCRIPT", new SkillSpec("TYPESCRIPT", "TypeScript", Pattern.compile("(?i)(?<![A-Za-z0-9])typescript(?![A-Za-z0-9])")));
        SKILL_SPECS.put("SQL", new SkillSpec("SQL", "SQL", Pattern.compile("(?i)(?<![A-Za-z0-9])sql(?![A-Za-z0-9])")));
        SKILL_SPECS.put("POSTGRESQL", new SkillSpec("POSTGRESQL", "PostgreSQL", Pattern.compile("(?i)(?<![A-Za-z0-9])postgres(?:ql)?(?![A-Za-z0-9])")));
        SKILL_SPECS.put("MYSQL", new SkillSpec("MYSQL", "MySQL", Pattern.compile("(?i)(?<![A-Za-z0-9])mysql(?![A-Za-z0-9])")));
        SKILL_SPECS.put("REACT", new SkillSpec("REACT", "React", Pattern.compile("(?i)(?<![A-Za-z0-9])react(?:js|\\.js)?(?![A-Za-z0-9])")));
        SKILL_SPECS.put("PYTHON", new SkillSpec("PYTHON", "Python", Pattern.compile("(?i)(?<![A-Za-z0-9])python(?![A-Za-z0-9])")));
        SKILL_SPECS.put("GO", new SkillSpec("GO", "Go", Pattern.compile("(?i)(?<![A-Za-z0-9])golang(?![A-Za-z0-9])|Go言語")));
        SKILL_SPECS.put("DOCKER", new SkillSpec("DOCKER", "Docker", Pattern.compile("(?i)(?<![A-Za-z0-9])docker(?![A-Za-z0-9])")));
        SKILL_SPECS.put("KUBERNETES", new SkillSpec("KUBERNETES", "Kubernetes", Pattern.compile("(?i)(?<![A-Za-z0-9])(?:kubernetes|k8s)(?![A-Za-z0-9])")));
        SKILL_SPECS.put("AWS", new SkillSpec("AWS", "AWS", Pattern.compile("(?i)(?<![A-Za-z0-9])aws(?![A-Za-z0-9])")));
        SKILL_SPECS.put("GIT", new SkillSpec("GIT", "Git", Pattern.compile("(?i)(?<![A-Za-z0-9])git(?:hub|lab)?(?![A-Za-z0-9])")));
        SKILL_SPECS.put("REST_API", new SkillSpec("REST_API", "REST API", Pattern.compile("(?i)(?<![A-Za-z0-9])rest(?:ful)?\\s*api(?![A-Za-z0-9])")));
        SKILL_SPECS.put("LINUX", new SkillSpec("LINUX", "Linux", Pattern.compile("(?i)(?<![A-Za-z0-9])linux(?![A-Za-z0-9])")));
        SKILL_SPECS.put("TAILWIND", new SkillSpec("TAILWIND", "Tailwind CSS", Pattern.compile("(?i)(?<![A-Za-z0-9])tailwind(?:\\s*css)?(?![A-Za-z0-9])")));
    }

    private static final Map<String, Pattern> SQL_SUB_CLAUSES = new LinkedHashMap<>();
    static {
        SQL_SUB_CLAUSES.put("SELECT", Pattern.compile("(?i)(?<![A-Za-z0-9_])select(?![A-Za-z0-9_])"));
        SQL_SUB_CLAUSES.put("JOIN", Pattern.compile("(?i)(?<![A-Za-z0-9_])(?:left\\s+|inner\\s+|outer\\s+)?join(?![A-Za-z0-9_])"));
        SQL_SUB_CLAUSES.put("GROUP BY", Pattern.compile("(?i)(?<![A-Za-z0-9_])group\\s+by(?![A-Za-z0-9_])"));
        SQL_SUB_CLAUSES.put("INDEX", Pattern.compile("(?i)(?<![A-Za-z0-9_])index(?:es|ing)?(?![A-Za-z0-9_])"));
        SQL_SUB_CLAUSES.put("TRANSACTION", Pattern.compile("(?i)(?<![A-Za-z0-9_])transaction(?:s)?(?![A-Za-z0-9_])"));
        SQL_SUB_CLAUSES.put("SUBQUERY", Pattern.compile("(?i)(?<![A-Za-z0-9_])subquer(?:y|ies)(?![A-Za-z0-9_])"));
        SQL_SUB_CLAUSES.put("WINDOW FUNCTION", Pattern.compile("(?i)(?<![A-Za-z0-9_])window\\s+function(?:s)?(?![A-Za-z0-9_])"));
    }

    private JdEvidenceMatchingEngine() {
    }

    public record ProjectEvidenceInput(
            UUID id,
            String projectKey,
            String name,
            String projectCategory,
            String contribution,
            String result,
            List<String> technologies,
            boolean confirmed,
            String locator
    ) {
    }

    public record WorkEvidenceInput(
            UUID id,
            String company,
            String role,
            String description,
            boolean confirmed,
            String locator
    ) {
    }

    public record CertEvidenceInput(
            UUID id,
            String name,
            String level,
            String status,
            boolean confirmed,
            String locator
    ) {
    }

    public record FactEvidenceInput(
            UUID id,
            String field,
            String factKey,
            String value,
            String sourceType,
            String locator,
            boolean confirmed
    ) {
    }

    public record CandidateEvidenceInput(
            String targetJapaneseLevel,
            List<ProjectEvidenceInput> projects,
            List<WorkEvidenceInput> workExperiences,
            List<CertEvidenceInput> certifications,
            List<FactEvidenceInput> facts
    ) {
    }

    public record EvidenceCitation(
            UUID sourceId,
            String sourceType,
            String field,
            String label,
            String locator,
            boolean confirmed,
            String status
    ) {
    }

    public record EvaluatedRequirement(
            UUID jdRequirementId,
            int seq,
            JdRequirementCategory category,
            BigDecimal weight,
            String criterion,
            String quote,
            JdMatchStatus status,
            BigDecimal fulfillment,
            int priorityRank,
            String reason,
            String matchedPart,
            String missingPart,
            String verificationQuestion,
            String preparationAction,
            List<EvidenceCitation> evidences
    ) {
    }

    public record EvaluationSummary(
            String ruleVersion,
            BigDecimal numerator,
            BigDecimal denominator,
            BigDecimal score,
            List<EvaluatedRequirement> items
    ) {
    }

    public static EvaluationSummary evaluate(
            List<JdRequirement> approvedRequirements,
            CandidateEvidenceInput candidateEvidence,
            String feedbackLang
    ) {
        boolean ja = "ja".equalsIgnoreCase(feedbackLang);
        IndexedProfileEvidence evidenceIndex = IndexedProfileEvidence.from(candidateEvidence);
        String targetJapaneseLevel = candidateEvidence != null ? candidateEvidence.targetJapaneseLevel() : null;

        List<EvaluatedRequirement> evaluated = new ArrayList<>(approvedRequirements.size());
        BigDecimal numerator = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        BigDecimal denominator = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);

        for (JdRequirement req : approvedRequirements) {
            EvaluatedRequirement item = evaluateSingle(req, evidenceIndex, targetJapaneseLevel, ja);
            evaluated.add(item);

            if (item.category() != JdRequirementCategory.UNCLEAR && item.fulfillment() != null) {
                denominator = denominator.add(item.weight()).setScale(4, RoundingMode.HALF_UP);
                numerator = numerator.add(item.weight().multiply(item.fulfillment())).setScale(4, RoundingMode.HALF_UP);
            }
        }

        // Sắp xếp ưu tiên mục bắt buộc còn thiếu và việc cần chuẩn bị lên trước
        evaluated.sort(Comparator.comparingInt(EvaluatedRequirement::priorityRank)
                .thenComparingInt(EvaluatedRequirement::seq));

        BigDecimal score = null;
        if (denominator.compareTo(BigDecimal.ZERO) > 0) {
            score = numerator
                    .multiply(new BigDecimal("100"))
                    .divide(denominator, 4, RoundingMode.HALF_UP);
        }

        return new EvaluationSummary(
                RULE_VERSION,
                numerator,
                denominator,
                score,
                List.copyOf(evaluated)
        );
    }

    private static EvaluatedRequirement evaluateSingle(
            JdRequirement req,
            IndexedProfileEvidence evidence,
            String targetJapaneseLevel,
            boolean ja
    ) {
        JdRequirementCategory category = req.getCategory();
        BigDecimal weight = switch (category) {
            case MUST -> WEIGHT_MUST;
            case PREFERRED -> WEIGHT_PREFERRED;
            case UNCLEAR -> WEIGHT_UNCLEAR;
        };

        String criterion = req.getCriterion();
        String quote = req.getQuote() != null ? req.getQuote() : "";
        // Luôn đánh giá dựa trên nội dung đã duyệt (criterion + quote), không tin skillCode cũ/trống
        String searchCorpus = criterion + "\n" + quote;

        // 1. Mục UNCLEAR: loại khỏi cả tử và mẫu, kèm lý do và câu hỏi xác minh
        if (category == JdRequirementCategory.UNCLEAR) {
            String reason = ja
                    ? "要件の基準が明確でないため、カバレッジ計算の分子・分母から除外しました。"
                    : "Tiêu chí chưa rõ mức yêu cầu nên được loại khỏi cả tử số và mẫu số.";
            String question = ja
                    ? "募集要項の「" + criterion + "」について、期待される具体水準を採用担当へ確認するか、ご自身の関連実績を補足できますか？"
                    : "Với mục chưa rõ \"" + criterion + "\", bạn muốn xác minh mức kỳ vọng cụ thể từ nhà tuyển dụng hay bổ sung thêm bằng chứng liên quan?";
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    category,
                    weight,
                    criterion,
                    quote,
                    JdMatchStatus.UNCLEAR,
                    null,
                    computePriorityRank(category, JdMatchStatus.UNCLEAR),
                    reason,
                    null,
                    null,
                    question,
                    ja ? "要件の詳細を確認し、明確になった時点で再照合してください。" : "Làm rõ mức yêu cầu cụ thể rồi đối chiếu lại.",
                    List.of()
            );
        }

        // 2. Yêu cầu kinh nghiệm đi làm chính thức (WORK_EXPERIENCE): không biến dự án thành việc làm
        if (WORK_EXPERIENCE_PATTERN.matcher(searchCorpus).find()) {
            return evaluateWorkExperienceRequirement(req, weight, searchCorpus, evidence, ja);
        }

        // 3. Yêu cầu chứng chỉ / cấp độ tiếng Nhật JLPT (N1–N5): không biến AWAITING_RESULT / PLANNED / tự khai thành đã đỗ
        String requiredJlpt = extractRequiredJlpt(criterion);
        if (requiredJlpt == null) {
            requiredJlpt = extractRequiredJlpt(quote);
        }
        if (requiredJlpt != null) {
            return evaluateJlptRequirement(req, weight, requiredJlpt, evidence, targetJapaneseLevel, ja);
        }

        // 4. Yêu cầu kỹ năng / công cụ kỹ thuật cụ thể (có thể kèm điều kiện con như SQL SELECT & JOIN)
        List<SkillSpec> requiredSkills = detectSkills(criterion);
        if (requiredSkills.isEmpty()) {
            requiredSkills = detectSkills(quote);
        }

        if (requiredSkills.size() == 1 && "SQL".equals(requiredSkills.get(0).code())) {
            List<String> requiredSqlClauses = detectSqlSubClauses(searchCorpus);
            if (requiredSqlClauses.size() >= 2) {
                return evaluateSqlSubClauseRequirement(req, weight, requiredSqlClauses, evidence, ja);
            }
        }

        if (requiredSkills.size() >= 2) {
            return evaluateMultiSkillRequirement(req, weight, requiredSkills, evidence, ja);
        }

        if (requiredSkills.size() == 1) {
            return evaluateSingleSkillRequirement(req, weight, requiredSkills.get(0), evidence, ja);
        }

        // 5. Tiêu chí tự do không thuộc danh mục kỹ năng cố định (ví dụ tiêu chí đã được người dùng chỉnh tự do)
        return evaluateFreeformRequirement(req, weight, criterion, evidence, ja);
    }

    private static EvaluatedRequirement evaluateWorkExperienceRequirement(
            JdRequirement req,
            BigDecimal weight,
            String searchCorpus,
            IndexedProfileEvidence evidence,
            boolean ja
    ) {
        List<SkillSpec> requiredSkills = detectSkills(searchCorpus);

        List<EvidenceCitation> confirmedWork = new ArrayList<>();
        for (WorkEntry work : evidence.confirmedWorkExperiences) {
            if (requiredSkills.isEmpty() || matchesAnySkill(work.searchableText, requiredSkills)) {
                confirmedWork.add(work.citation);
            }
        }
        if (!confirmedWork.isEmpty()) {
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.MET,
                    FULFILLMENT_MET,
                    computePriorityRank(req.getCategory(), JdMatchStatus.MET),
                    ja
                            ? "確認済みの実務経験データにより要件を満たしています。"
                            : "Có bằng chứng kinh nghiệm làm việc chính thức đã xác nhận đáp ứng yêu cầu.",
                    null,
                    null,
                    null,
                    null,
                    List.copyOf(confirmedWork)
            );
        }

        List<EvidenceCitation> unconfirmedWork = new ArrayList<>();
        for (WorkEntry work : evidence.unconfirmedWorkExperiences) {
            if (requiredSkills.isEmpty() || matchesAnySkill(work.searchableText, requiredSkills)) {
                unconfirmedWork.add(work.citation);
            }
        }
        if (!unconfirmedWork.isEmpty()) {
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.NEEDS_VERIFICATION,
                    FULFILLMENT_ZERO,
                    computePriorityRank(req.getCategory(), JdMatchStatus.NEEDS_VERIFICATION),
                    ja
                            ? "実務経験の記録はありますが未確認状態のため、確定済み根拠としては計上していません。"
                            : "Hồ sơ có mục kinh nghiệm làm việc nhưng chưa được xác nhận nên chưa tính điểm.",
                    null,
                    ja ? "実務経験の確認" : "Xác nhận kinh nghiệm làm việc",
                    ja
                            ? "登録されている実務経験の内容と期間をご確認のうえ、確認済みとして確定しますか？"
                            : "Bạn có thể rà soát và xác nhận mục kinh nghiệm làm việc đang chờ xác minh trong hồ sơ không?",
                    ja ? "プロフィールで実務経験を確認済みに更新してください。" : "Xác nhận mục kinh nghiệm làm việc trong hồ sơ nếu chính xác.",
                    List.copyOf(unconfirmedWork)
            );
        }

        boolean hasOnlyProjects = !evidence.confirmedProjects.isEmpty();
        String reason = hasOnlyProjects
                ? (ja
                        ? "学習・個人・チームプロジェクトのみが確認されており、実務経験としては自動変換しません。"
                        : "Hồ sơ hiện chỉ có dự án học tập/cá nhân/nhóm; hệ thống không tự biến dự án thành kinh nghiệm làm việc chính thức.")
                : (ja
                        ? "プロフィール内に確認済みの実務経験の根拠が見つかりませんでした。"
                        : "Chưa tìm thấy bằng chứng kinh nghiệm làm việc chính thức đã xác nhận trong hồ sơ.");

        return new EvaluatedRequirement(
                req.getId(),
                req.getSeq(),
                req.getCategory(),
                weight,
                req.getCriterion(),
                req.getQuote(),
                JdMatchStatus.MISSING_EVIDENCE,
                FULFILLMENT_ZERO,
                computePriorityRank(req.getCategory(), JdMatchStatus.MISSING_EVIDENCE),
                reason,
                null,
                ja ? "確認済みの実務経験" : "Kinh nghiệm làm việc chính thức đã xác nhận",
                ja
                        ? "アルバイト・インターン・正社員などの実務経験が別にある場合、プロフィールに根拠付きで追加しますか？"
                        : "Bạn có kinh nghiệm thực tập hoặc làm việc chính thức nào chưa cập nhật vào hồ sơ không?",
                ja
                        ? "実務経験がある場合は期間・担当内容を追加するか、プロジェクト実績での代替説明を準備してください。"
                        : "Bổ sung kinh nghiệm thực tập/làm việc nếu có, hoặc chuẩn bị cách trình bày dự án thực tế phù hợp.",
                List.of()
        );
    }

    private static EvaluatedRequirement evaluateJlptRequirement(
            JdRequirement req,
            BigDecimal weight,
            String requiredLevel,
            IndexedProfileEvidence evidence,
            String targetJapaneseLevel,
            boolean ja
    ) {
        int requiredRank = jlptRank(requiredLevel);

        List<EvidenceCitation> achievedMatched = new ArrayList<>();
        List<EvidenceCitation> unverifiedOrAwaiting = new ArrayList<>();
        String highestAchievedLower = null;
        int highestAchievedLowerRank = 0;

        for (CertEntry cert : evidence.certifications) {
            if (cert.jlptLevel == null) {
                continue;
            }
            int rank = jlptRank(cert.jlptLevel);
            if (cert.confirmed && "ACHIEVED".equalsIgnoreCase(cert.status)) {
                if (rank >= requiredRank) {
                    achievedMatched.add(cert.citation);
                } else if (rank > highestAchievedLowerRank) {
                    highestAchievedLowerRank = rank;
                    highestAchievedLower = cert.jlptLevel;
                }
            } else if (rank >= requiredRank) {
                // Chứng chỉ ở mức yêu cầu nhưng đang AWAITING_RESULT / PLANNED hoặc chưa confirmed -> NEEDS_VERIFICATION
                unverifiedOrAwaiting.add(cert.citation);
            }
        }

        if (!achievedMatched.isEmpty()) {
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.MET,
                    FULFILLMENT_MET,
                    computePriorityRank(req.getCategory(), JdMatchStatus.MET),
                    ja
                            ? "確認済み・取得済みのJLPT資格により " + requiredLevel + " 要件を満たしています。"
                            : "Có chứng chỉ JLPT đã đạt và đã xác nhận đáp ứng mức " + requiredLevel + ".",
                    null,
                    null,
                    null,
                    null,
                    List.copyOf(achievedMatched)
            );
        }

        if (!unverifiedOrAwaiting.isEmpty()) {
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.NEEDS_VERIFICATION,
                    FULFILLMENT_ZERO,
                    computePriorityRank(req.getCategory(), JdMatchStatus.NEEDS_VERIFICATION),
                    ja
                            ? "JLPT " + requiredLevel + " 相当の記載はありますが、結果待ち・予定または未確認のため合格済みとはみなしません。"
                            : "Hồ sơ có mục JLPT " + requiredLevel + " ở trạng thái chờ kết quả, dự kiến hoặc chưa xác nhận nên không tính là đã đỗ.",
                    null,
                    ja ? "JLPT " + requiredLevel + " 合格済み証明" : "Bằng chứng đã đỗ JLPT " + requiredLevel,
                    ja
                            ? "JLPT " + requiredLevel + " の公式合格結果が確定している場合、ステータスを取得済み・確認済みに更新できますか？"
                            : "Bạn đã có kết quả chính thức đỗ JLPT " + requiredLevel + " chưa để cập nhật và xác nhận trong hồ sơ?",
                    ja
                            ? "公式結果を受け取り次第、取得済み資格として根拠URLまたは証明書情報とともに登録してください。"
                            : "Khi có kết quả chính thức, cập nhật trạng thái đã đạt kèm nguồn chứng nhận; nếu đang chờ thi, chuẩn bị kế hoạch ôn luyện.",
                    List.copyOf(unverifiedOrAwaiting)
            );
        }

        boolean selfDeclaredTargetMeets = targetJapaneseLevel != null
                && jlptRank(targetJapaneseLevel) >= requiredRank;

        String reason;
        if (selfDeclaredTargetMeets) {
            reason = ja
                    ? "目標設定の自己申告レベル（" + targetJapaneseLevel + "）は確認済み合格資格とはみなさないため、根拠不足として扱います。"
                    : "Trình độ tiếng Nhật tự khai ở mục tiêu (" + targetJapaneseLevel + ") không được tính là đã đỗ JLPT " + requiredLevel + "; hồ sơ chưa có chứng chỉ đã đạt.";
        } else if (highestAchievedLower != null) {
            reason = ja
                    ? "確認済みJLPTは " + highestAchievedLower + " までであり、要件の " + requiredLevel + " に達する合格根拠がありません。"
                    : "Hồ sơ hiện mới xác nhận JLPT " + highestAchievedLower + ", chưa có bằng chứng đạt mức " + requiredLevel + ".";
        } else {
            reason = ja
                    ? "プロフィール内に確認済み・取得済みのJLPT " + requiredLevel + " の根拠が見つかりませんでした。"
                    : "Chưa tìm thấy bằng chứng chứng chỉ JLPT " + requiredLevel + " đã đạt và được xác nhận trong hồ sơ.";
        }

        return new EvaluatedRequirement(
                req.getId(),
                req.getSeq(),
                req.getCategory(),
                weight,
                req.getCriterion(),
                req.getQuote(),
                JdMatchStatus.MISSING_EVIDENCE,
                FULFILLMENT_ZERO,
                computePriorityRank(req.getCategory(), JdMatchStatus.MISSING_EVIDENCE),
                reason,
                null,
                "JLPT " + requiredLevel,
                ja
                        ? "JLPT " + requiredLevel + " 相当の公式資格をお持ちの場合、プロフィールへ追加して確認しますか？"
                        : "Bạn đã có chứng chỉ JLPT " + requiredLevel + " chính thức hoặc bằng chứng năng lực tương đương để bổ sung vào hồ sơ chưa?",
                ja
                        ? "JLPT " + requiredLevel + " の取得計画または日本語面接対策を優先して準備してください。"
                        : "Chuẩn bị kế hoạch thi JLPT " + requiredLevel + " hoặc bổ sung bằng chứng giao tiếp tiếng Nhật nếu đã có.",
                List.of()
        );
    }

    private static EvaluatedRequirement evaluateSqlSubClauseRequirement(
            JdRequirement req,
            BigDecimal weight,
            List<String> requiredClauses,
            IndexedProfileEvidence evidence,
            boolean ja
    ) {
        List<String> matchedClauses = new ArrayList<>();
        List<String> missingClauses = new ArrayList<>();
        Map<UUID, EvidenceCitation> matchedEvidenceMap = new LinkedHashMap<>();
        Map<UUID, EvidenceCitation> unverifiedEvidenceMap = new LinkedHashMap<>();

        List<SkillTextEntry> confirmedSqlEntries = evidence.findConfirmedEntriesMatching(SKILL_SPECS.get("SQL"));
        List<SkillTextEntry> unverifiedSqlEntries = evidence.findUnverifiedEntriesMatching(SKILL_SPECS.get("SQL"));

        for (String clause : requiredClauses) {
            Pattern clausePattern = SQL_SUB_CLAUSES.get(clause);
            boolean confirmedHit = false;
            for (SkillTextEntry entry : confirmedSqlEntries) {
                if (clausePattern.matcher(entry.searchableText).find()) {
                    confirmedHit = true;
                    matchedEvidenceMap.putIfAbsent(entry.citation.sourceId(), entry.citation);
                }
            }
            if (confirmedHit) {
                matchedClauses.add(clause);
            } else {
                missingClauses.add(clause);
                for (SkillTextEntry entry : unverifiedSqlEntries) {
                    if (clausePattern.matcher(entry.searchableText).find()) {
                        unverifiedEvidenceMap.putIfAbsent(entry.citation.sourceId(), entry.citation);
                    }
                }
            }
        }

        if (!matchedClauses.isEmpty() && missingClauses.isEmpty()) {
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.MET,
                    FULFILLMENT_MET,
                    computePriorityRank(req.getCategory(), JdMatchStatus.MET),
                    ja
                            ? "確認済みのSQL根拠により " + String.join("・", matchedClauses) + " のすべてを満たしています。"
                            : "Có bằng chứng SQL đã xác nhận bao phủ đủ các nội dung: " + String.join(", ", matchedClauses) + ".",
                    String.join(", ", matchedClauses),
                    null,
                    null,
                    null,
                    List.copyOf(matchedEvidenceMap.values())
            );
        }

        if (!matchedClauses.isEmpty()) {
            String matchedText = String.join(", ", matchedClauses);
            String missingText = String.join(", ", missingClauses);
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.PARTIAL,
                    FULFILLMENT_PARTIAL,
                    computePriorityRank(req.getCategory(), JdMatchStatus.PARTIAL),
                    ja
                            ? "SQLのうち " + matchedText + " は確認済み根拠がありますが、" + missingText + " の根拠が未確認のため部分一致（0.5）としました。"
                            : "Đã có bằng chứng xác nhận phần " + matchedText + ", nhưng chưa có bằng chứng cho phần " + missingText + " nên tính đáp ứng một phần (0,5).",
                    matchedText,
                    missingText,
                    ja
                            ? "SQLの " + missingText + " を使った実装経験や課題実績があれば、根拠付きで補足できますか？"
                            : "Bạn đã từng thực hành SQL phần " + missingText + " trong dự án hoặc bài tập nào để bổ sung bằng chứng chưa?",
                    ja
                            ? "SQL（" + missingText + "）の練習クエリ・実例を整理し、プロフィールに根拠を追加してください。"
                            : "Ôn tập và bổ sung ví dụ thực hành SQL phần " + missingText + " vào hồ sơ nếu đã có.",
                    List.copyOf(matchedEvidenceMap.values())
            );
        }

        if (!unverifiedSqlEntries.isEmpty() || !unverifiedEvidenceMap.isEmpty()) {
            Map<UUID, EvidenceCitation> allUnverified = new LinkedHashMap<>(unverifiedEvidenceMap);
            for (SkillTextEntry entry : unverifiedSqlEntries) {
                allUnverified.putIfAbsent(entry.citation.sourceId(), entry.citation);
            }
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.NEEDS_VERIFICATION,
                    FULFILLMENT_ZERO,
                    computePriorityRank(req.getCategory(), JdMatchStatus.NEEDS_VERIFICATION),
                    ja
                            ? "SQL関連の記載は未確認データまたは技術一覧にのみ存在するため、確認後にのみ計上します。"
                            : "Hồ sơ chỉ có mục SQL chưa xác nhận hoặc nằm trong danh sách công nghệ nên cần xác minh trước khi tính điểm.",
                    null,
                    "SQL (" + String.join(", ", requiredClauses) + ")",
                    ja
                            ? "未確認のSQL項目（" + String.join("・", requiredClauses) + "）について、ご自身の具体的な実装内容を確定できますか？"
                            : "Bạn có thể xác nhận rõ mức độ thực hành SQL (" + String.join(", ", requiredClauses) + ") từ dữ kiện đang chờ xác minh không?",
                    ja
                            ? "プロフィールでSQLの具体的な活用範囲（" + String.join("・", requiredClauses) + "）を確認済みにしてください。"
                            : "Xác nhận cụ thể phạm vi SQL (" + String.join(", ", requiredClauses) + ") trong hồ sơ.",
                    List.copyOf(allUnverified.values())
            );
        }

        return new EvaluatedRequirement(
                req.getId(),
                req.getSeq(),
                req.getCategory(),
                weight,
                req.getCriterion(),
                req.getQuote(),
                JdMatchStatus.MISSING_EVIDENCE,
                FULFILLMENT_ZERO,
                computePriorityRank(req.getCategory(), JdMatchStatus.MISSING_EVIDENCE),
                ja
                        ? "プロフィールに確認済みのSQL根拠がありません（PostgreSQL等の名称のみからSQL能力を自動推測しません）。"
                        : "Chưa tìm thấy bằng chứng SQL đã xác nhận trong hồ sơ (hệ thống không tự suy SQL từ tên công cụ như PostgreSQL).",
                null,
                "SQL (" + String.join(", ", requiredClauses) + ")",
                ja
                        ? "SQL（" + String.join("・", requiredClauses) + "）を使用した経験がある場合、具体的な根拠をプロフィールへ追加しますか？"
                        : "Bạn đã từng sử dụng SQL (" + String.join(", ", requiredClauses) + ") ở dự án hoặc môn học nào để bổ sung bằng chứng chưa?",
                ja
                        ? "SQLの " + String.join("・", requiredClauses) + " に関する実践例を準備してください。"
                        : "Chuẩn bị ví dụ thực hành SQL (" + String.join(", ", requiredClauses) + ") và cập nhật bằng chứng vào hồ sơ.",
                List.of()
        );
    }

    private static EvaluatedRequirement evaluateMultiSkillRequirement(
            JdRequirement req,
            BigDecimal weight,
            List<SkillSpec> requiredSkills,
            IndexedProfileEvidence evidence,
            boolean ja
    ) {
        List<String> matchedNames = new ArrayList<>();
        List<String> missingNames = new ArrayList<>();
        Map<UUID, EvidenceCitation> matchedEvidenceMap = new LinkedHashMap<>();
        Map<UUID, EvidenceCitation> unverifiedEvidenceMap = new LinkedHashMap<>();

        for (SkillSpec spec : requiredSkills) {
            List<SkillTextEntry> confirmed = evidence.findConfirmedEntriesMatching(spec);
            if (!confirmed.isEmpty()) {
                matchedNames.add(spec.displayName());
                for (SkillTextEntry entry : confirmed) {
                    matchedEvidenceMap.putIfAbsent(entry.citation.sourceId(), entry.citation);
                }
            } else {
                missingNames.add(spec.displayName());
                for (SkillTextEntry entry : evidence.findUnverifiedEntriesMatching(spec)) {
                    unverifiedEvidenceMap.putIfAbsent(entry.citation.sourceId(), entry.citation);
                }
            }
        }

        if (missingNames.isEmpty()) {
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.MET,
                    FULFILLMENT_MET,
                    computePriorityRank(req.getCategory(), JdMatchStatus.MET),
                    ja
                            ? "確認済み根拠により " + String.join("・", matchedNames) + " のすべてを満たしています。"
                            : "Có bằng chứng đã xác nhận đáp ứng đủ: " + String.join(", ", matchedNames) + ".",
                    String.join(", ", matchedNames),
                    null,
                    null,
                    null,
                    List.copyOf(matchedEvidenceMap.values())
            );
        }

        if (!matchedNames.isEmpty()) {
            String matchedText = String.join(", ", matchedNames);
            String missingText = String.join(", ", missingNames);
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.PARTIAL,
                    FULFILLMENT_PARTIAL,
                    computePriorityRank(req.getCategory(), JdMatchStatus.PARTIAL),
                    ja
                            ? matchedText + " は確認済み根拠がありますが、" + missingText + " の根拠が不足しているため部分一致（0.5）としました。"
                            : "Đã có bằng chứng xác nhận phần " + matchedText + ", còn thiếu bằng chứng cho phần " + missingText + " nên tính một phần (0,5).",
                    matchedText,
                    missingText,
                    ja
                            ? missingText + " に関する実践経験がある場合、プロフィールに根拠を追加できますか？"
                            : "Bạn đã có trải nghiệm thực hành với " + missingText + " để bổ sung bằng chứng vào hồ sơ chưa?",
                    ja
                            ? missingText + " の学習・実践例を準備し、根拠を補足してください。"
                            : "Ưu tiên bổ sung thực hành hoặc bằng chứng cho " + missingText + ".",
                    List.copyOf(matchedEvidenceMap.values())
            );
        }

        if (!unverifiedEvidenceMap.isEmpty()) {
            String allNames = String.join(", ", missingNames);
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.NEEDS_VERIFICATION,
                    FULFILLMENT_ZERO,
                    computePriorityRank(req.getCategory(), JdMatchStatus.NEEDS_VERIFICATION),
                    ja
                            ? allNames + " は未確認データまたは技術一覧にのみ記載されているため、確認前には計上しません。"
                            : allNames + " chỉ mới xuất hiện ở dữ kiện chưa xác nhận hoặc danh sách công nghệ nên cần xác minh trước khi tính điểm.",
                    null,
                    allNames,
                    ja
                            ? "未確認項目の " + allNames + " について、ご自身が直接担当した内容を確定できますか？"
                            : "Bạn có thể xác nhận phần đóng góp cá nhân thực tế với " + allNames + " trong hồ sơ không?",
                    ja
                            ? "プロフィールで " + allNames + " の根拠を確認済みにして再照合してください。"
                            : "Xác nhận bằng chứng thực tế của " + allNames + " trong hồ sơ rồi đối chiếu lại.",
                    List.copyOf(unverifiedEvidenceMap.values())
            );
        }

        String allNames = String.join(", ", missingNames);
        return new EvaluatedRequirement(
                req.getId(),
                req.getSeq(),
                req.getCategory(),
                weight,
                req.getCriterion(),
                req.getQuote(),
                JdMatchStatus.MISSING_EVIDENCE,
                FULFILLMENT_ZERO,
                computePriorityRank(req.getCategory(), JdMatchStatus.MISSING_EVIDENCE),
                ja
                        ? "プロフィール内に " + allNames + " の確認済み根拠が見つかりませんでした。"
                        : "Chưa có bằng chứng đã xác nhận cho " + allNames + " trong hồ sơ.",
                null,
                allNames,
                ja
                        ? allNames + " を用いた経験があれば、根拠付きでプロフィールへ追加しますか？"
                        : "Bạn đã từng sử dụng " + allNames + " trong dự án hoặc học tập để bổ sung vào hồ sơ chưa?",
                ja
                        ? allNames + " の基礎習得または実践例の整理を計画してください。"
                        : "Lên kế hoạch bổ sung thực hành hoặc bằng chứng cho " + allNames + ".",
                List.of()
        );
    }

    private static EvaluatedRequirement evaluateSingleSkillRequirement(
            JdRequirement req,
            BigDecimal weight,
            SkillSpec spec,
            IndexedProfileEvidence evidence,
            boolean ja
    ) {
        List<SkillTextEntry> confirmed = evidence.findConfirmedEntriesMatching(spec);
        if (!confirmed.isEmpty()) {
            List<EvidenceCitation> citations = confirmed.stream()
                    .map(entry -> entry.citation)
                    .toList();
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.MET,
                    FULFILLMENT_MET,
                    computePriorityRank(req.getCategory(), JdMatchStatus.MET),
                    ja
                            ? "確認済みの根拠により " + spec.displayName() + " 要件を満たしています。"
                            : "Có bằng chứng đã xác nhận đáp ứng yêu cầu về " + spec.displayName() + ".",
                    spec.displayName(),
                    null,
                    null,
                    null,
                    citations
            );
        }

        List<SkillTextEntry> unverified = evidence.findUnverifiedEntriesMatching(spec);
        if (!unverified.isEmpty()) {
            List<EvidenceCitation> citations = unverified.stream()
                    .map(entry -> entry.citation)
                    .toList();
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.NEEDS_VERIFICATION,
                    FULFILLMENT_ZERO,
                    computePriorityRank(req.getCategory(), JdMatchStatus.NEEDS_VERIFICATION),
                    ja
                            ? spec.displayName() + " は未確認項目または技術一覧にのみ存在するため、確認済みの個人スキルとしては計上しません。"
                            : spec.displayName() + " hiện chỉ nằm ở dữ kiện chưa xác nhận hoặc danh sách công nghệ, nên chưa được tính là kỹ năng cá nhân đã xác nhận.",
                    null,
                    spec.displayName(),
                    ja
                            ? spec.displayName() + " について、ご自身が直接実装した内容を確認済みとしてプロフィールに確定しますか？"
                            : "Bạn đã trực tiếp triển khai phần nào với " + spec.displayName() + " và có muốn xác nhận dữ kiện này trong hồ sơ không?",
                    ja
                            ? "プロフィールで " + spec.displayName() + " の根拠を確認済みに更新してから再照合してください。"
                            : "Xác nhận rõ đóng góp cá nhân với " + spec.displayName() + " trong hồ sơ rồi đối chiếu lại.",
                    citations
            );
        }

        return new EvaluatedRequirement(
                req.getId(),
                req.getSeq(),
                req.getCategory(),
                weight,
                req.getCriterion(),
                req.getQuote(),
                JdMatchStatus.MISSING_EVIDENCE,
                FULFILLMENT_ZERO,
                computePriorityRank(req.getCategory(), JdMatchStatus.MISSING_EVIDENCE),
                ja
                        ? "プロフィール内に " + spec.displayName() + " の確認済み根拠がまだ記録されていません。"
                        : "Chưa tìm thấy bằng chứng đã xác nhận cho " + spec.displayName() + " trong phiên bản hồ sơ này.",
                null,
                spec.displayName(),
                ja
                        ? spec.displayName() + " を使った学習や開発経験がある場合、根拠を添えてプロフィールへ追加しますか？"
                        : "Bạn đã từng học hoặc làm dự án với " + spec.displayName() + " để bổ sung bằng chứng vào hồ sơ chưa?",
                ja
                        ? spec.displayName() + " の実践例を整理するか、基礎学習タスクを準備してください。"
                        : "Bổ sung bằng chứng nếu bạn đã có kinh nghiệm với " + spec.displayName() + ", hoặc đưa vào danh sách cần ôn luyện.",
                List.of()
        );
    }

    private static EvaluatedRequirement evaluateFreeformRequirement(
            JdRequirement req,
            BigDecimal weight,
            String criterion,
            IndexedProfileEvidence evidence,
            boolean ja
    ) {
        String normalizedCriterion = criterion.trim().toLowerCase(Locale.ROOT);
        List<EvidenceCitation> confirmedHits = new ArrayList<>();
        List<EvidenceCitation> unverifiedHits = new ArrayList<>();

        if (normalizedCriterion.length() >= 3) {
            for (SkillTextEntry entry : evidence.confirmedEntries) {
                if (entry.searchableText.toLowerCase(Locale.ROOT).contains(normalizedCriterion)) {
                    confirmedHits.add(entry.citation);
                }
            }
            if (confirmedHits.isEmpty()) {
                for (SkillTextEntry entry : evidence.unverifiedEntries) {
                    if (entry.searchableText.toLowerCase(Locale.ROOT).contains(normalizedCriterion)) {
                        unverifiedHits.add(entry.citation);
                    }
                }
            }
        }

        if (!confirmedHits.isEmpty()) {
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.MET,
                    FULFILLMENT_MET,
                    computePriorityRank(req.getCategory(), JdMatchStatus.MET),
                    ja
                            ? "確認済みプロフィール根拠が要件内容と一致しています。"
                            : "Có bằng chứng đã xác nhận trong hồ sơ khớp với tiêu chí đã duyệt.",
                    criterion,
                    null,
                    null,
                    null,
                    List.copyOf(confirmedHits)
            );
        }

        if (!unverifiedHits.isEmpty()) {
            return new EvaluatedRequirement(
                    req.getId(),
                    req.getSeq(),
                    req.getCategory(),
                    weight,
                    req.getCriterion(),
                    req.getQuote(),
                    JdMatchStatus.NEEDS_VERIFICATION,
                    FULFILLMENT_ZERO,
                    computePriorityRank(req.getCategory(), JdMatchStatus.NEEDS_VERIFICATION),
                    ja
                            ? "関連する未確認データがありますが、確認済みになるまでは計上しません。"
                            : "Có dữ kiện liên quan đang chờ xác minh nên chưa được tính điểm.",
                    null,
                    criterion,
                    ja
                            ? "「" + criterion + "」に関連する未確認項目をプロフィールで確定しますか？"
                            : "Bạn có muốn kiểm tra và xác nhận dữ kiện liên quan đến \"" + criterion + "\" trong hồ sơ không?",
                    ja ? "未確認データを確認済みにして再照合してください。" : "Xác nhận dữ kiện liên quan rồi đối chiếu lại.",
                    List.copyOf(unverifiedHits)
            );
        }

        return new EvaluatedRequirement(
                req.getId(),
                req.getSeq(),
                req.getCategory(),
                weight,
                req.getCriterion(),
                req.getQuote(),
                JdMatchStatus.MISSING_EVIDENCE,
                FULFILLMENT_ZERO,
                computePriorityRank(req.getCategory(), JdMatchStatus.MISSING_EVIDENCE),
                ja
                        ? "「" + criterion + "」を裏付ける確認済み根拠がプロフィールに見つかりませんでした。"
                        : "Chưa tìm thấy bằng chứng đã xác nhận trong hồ sơ cho tiêu chí \"" + criterion + "\".",
                null,
                criterion,
                ja
                        ? "「" + criterion + "」に関する経験・実績をお持ちの場合、根拠付きでプロフィールへ追記しますか？"
                        : "Bạn có trải nghiệm hoặc bằng chứng nào liên quan đến \"" + criterion + "\" để bổ sung vào hồ sơ không?",
                ja
                        ? "「" + criterion + "」に対応する具体的な根拠または学習計画を準備してください。"
                        : "Bổ sung bằng chứng hoặc lên kế hoạch chuẩn bị cho tiêu chí \"" + criterion + "\".",
                List.of()
        );
    }

    private static int computePriorityRank(JdRequirementCategory category, JdMatchStatus status) {
        if (category == JdRequirementCategory.MUST) {
            return switch (status) {
                case MISSING_EVIDENCE, NEEDS_VERIFICATION -> 1;
                case PARTIAL -> 2;
                case MET -> 6;
                case UNCLEAR -> 5;
            };
        }
        if (category == JdRequirementCategory.PREFERRED) {
            return switch (status) {
                case MISSING_EVIDENCE, NEEDS_VERIFICATION -> 3;
                case PARTIAL -> 4;
                case MET -> 7;
                case UNCLEAR -> 5;
            };
        }
        return 5;
    }

    private static List<SkillSpec> detectSkills(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<SkillSpec> found = new ArrayList<>();
        for (SkillSpec spec : SKILL_SPECS.values()) {
            if (spec.pattern().matcher(text).find()) {
                found.add(spec);
            }
        }
        return found;
    }

    private static List<String> detectSqlSubClauses(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        Set<String> found = new LinkedHashSet<>();
        for (Map.Entry<String, Pattern> entry : SQL_SUB_CLAUSES.entrySet()) {
            if (entry.getValue().matcher(text).find()) {
                found.add(entry.getKey());
            }
        }
        return List.copyOf(found);
    }

    private static String extractRequiredJlpt(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        Matcher matcher = JLPT_PATTERN.matcher(text);
        if (matcher.find()) {
            return matcher.group(1).toUpperCase(Locale.ROOT);
        }
        return null;
    }

    private static int jlptRank(String level) {
        if (level == null) {
            return 0;
        }
        return switch (level.trim().toUpperCase(Locale.ROOT)) {
            case "N5" -> 1;
            case "N4" -> 2;
            case "N3" -> 3;
            case "N2" -> 4;
            case "N1" -> 5;
            default -> 0;
        };
    }

    private static boolean matchesAnySkill(String text, List<SkillSpec> skills) {
        for (SkillSpec spec : skills) {
            if (spec.pattern().matcher(text).find()) {
                return true;
            }
        }
        return false;
    }

    private record SkillSpec(String code, String displayName, Pattern pattern) {
    }

    private record SkillTextEntry(EvidenceCitation citation, String searchableText) {
    }

    private record WorkEntry(EvidenceCitation citation, String searchableText) {
    }

    private record CertEntry(EvidenceCitation citation, String jlptLevel, String status, boolean confirmed) {
    }

    private static final class IndexedProfileEvidence {
        final List<SkillTextEntry> confirmedEntries = new ArrayList<>();
        final List<SkillTextEntry> unverifiedEntries = new ArrayList<>();
        final List<WorkEntry> confirmedWorkExperiences = new ArrayList<>();
        final List<WorkEntry> unconfirmedWorkExperiences = new ArrayList<>();
        final List<ProjectEvidenceInput> confirmedProjects = new ArrayList<>();
        final List<CertEntry> certifications = new ArrayList<>();

        static IndexedProfileEvidence from(CandidateEvidenceInput candidate) {
            IndexedProfileEvidence index = new IndexedProfileEvidence();
            if (candidate == null) {
                return index;
            }

            // 1. Dự án: đóng góp cá nhân đã xác nhận làm bằng chứng kỹ năng thực hành (KHÔNG phải việc làm chính thức);
            // danh sách technologies trong dự án KHÔNG tự suy thành kỹ năng cá nhân đã xác nhận (BR-031)
            for (ProjectEvidenceInput project : candidate.projects()) {
                String contributionText = safe(project.contribution()) + " " + safe(project.result());
                EvidenceCitation projCitation = new EvidenceCitation(
                        project.id(),
                        "PROJECT",
                        "PROJECT",
                        project.name(),
                        project.locator() != null ? project.locator() : "project:" + project.projectKey(),
                        project.confirmed(),
                        project.projectCategory()
                );

                if (project.confirmed()) {
                    index.confirmedProjects.add(project);
                    if (!contributionText.isBlank()) {
                        index.confirmedEntries.add(new SkillTextEntry(projCitation, contributionText));
                    }
                } else if (!contributionText.isBlank()) {
                    index.unverifiedEntries.add(new SkillTextEntry(projCitation, contributionText));
                }

                if (project.technologies() != null && !project.technologies().isEmpty()) {
                    String techText = String.join(", ", project.technologies());
                    EvidenceCitation techCitation = new EvidenceCitation(
                            project.id(),
                            "PROJECT",
                            "TECHNOLOGY",
                            project.name() + " (" + techText + ")",
                            project.locator() != null ? project.locator() : "project:" + project.projectKey(),
                            false,
                            "UNVERIFIED_TECH_LIST"
                    );
                    index.unverifiedEntries.add(new SkillTextEntry(techCitation, techText));
                }
            }

            // 2. Kinh nghiệm làm việc chính thức (WORK_EXPERIENCE)
            for (WorkEvidenceInput work : candidate.workExperiences()) {
                String workText = safe(work.company()) + " " + safe(work.role()) + " " + safe(work.description());
                EvidenceCitation workCitation = new EvidenceCitation(
                        work.id(),
                        "WORK_EXPERIENCE",
                        "WORK_EXPERIENCE",
                        (work.company() + " - " + work.role()).trim(),
                        work.locator() != null ? work.locator() : "manual",
                        work.confirmed(),
                        null
                );
                if (work.confirmed()) {
                    index.confirmedWorkExperiences.add(new WorkEntry(workCitation, workText));
                    index.confirmedEntries.add(new SkillTextEntry(workCitation, workText));
                } else {
                    index.unconfirmedWorkExperiences.add(new WorkEntry(workCitation, workText));
                    index.unverifiedEntries.add(new SkillTextEntry(workCitation, workText));
                }
            }

            // 3. Chứng chỉ (CERTIFICATION): chỉ ACHIEVED + confirmed mới tính đạt (TC-024)
            for (CertEvidenceInput cert : candidate.certifications()) {
                String label = cert.level() != null && !cert.level().isBlank()
                        ? cert.name() + " " + cert.level()
                        : cert.name();
                String certSearch = safe(cert.name()) + " " + safe(cert.level());
                String jlptLevel = extractRequiredJlpt(certSearch);
                EvidenceCitation certCitation = new EvidenceCitation(
                        cert.id(),
                        "CERTIFICATION",
                        "CERTIFICATION",
                        label,
                        cert.locator() != null ? cert.locator() : "manual",
                        cert.confirmed(),
                        cert.status()
                );
                index.certifications.add(new CertEntry(certCitation, jlptLevel, cert.status(), cert.confirmed()));

                if (cert.confirmed() && "ACHIEVED".equalsIgnoreCase(cert.status())) {
                    index.confirmedEntries.add(new SkillTextEntry(certCitation, certSearch));
                } else {
                    index.unverifiedEntries.add(new SkillTextEntry(certCitation, certSearch));
                }
            }

            // 4. Các dữ kiện hồ sơ khác (SKILL, TECHNOLOGY, EDUCATION, SUMMARY...)
            for (FactEvidenceInput fact : candidate.facts()) {
                String field = fact.field() != null ? fact.field().toUpperCase(Locale.ROOT) : "";
                if ("WORK_EXPERIENCE".equals(field) || "CERTIFICATION".equals(field) || "PROJECT".equals(field)) {
                    continue;
                }
                String text = safe(fact.factKey()) + " " + safe(fact.value());
                EvidenceCitation citation = new EvidenceCitation(
                        fact.id(),
                        fact.sourceType(),
                        field,
                        fact.factKey(),
                        fact.locator(),
                        fact.confirmed(),
                        null
                );

                // BR-031: TECHNOLOGY không bao giờ tự biến thành kỹ năng cá nhân đã xác nhận
                if ("TECHNOLOGY".equals(field) || "GITHUB".equals(field)) {
                    index.unverifiedEntries.add(new SkillTextEntry(
                            new EvidenceCitation(
                                    fact.id(),
                                    fact.sourceType(),
                                    field,
                                    fact.factKey(),
                                    fact.locator(),
                                    false,
                                    "UNVERIFIED_TECH_LIST"
                            ),
                            text
                    ));
                } else if (fact.confirmed()) {
                    index.confirmedEntries.add(new SkillTextEntry(citation, text));
                } else {
                    index.unverifiedEntries.add(new SkillTextEntry(citation, text));
                }
            }

            return index;
        }

        List<SkillTextEntry> findConfirmedEntriesMatching(SkillSpec spec) {
            List<SkillTextEntry> hits = new ArrayList<>();
            for (SkillTextEntry entry : confirmedEntries) {
                if (spec.pattern().matcher(entry.searchableText).find()) {
                    hits.add(entry);
                }
            }
            return hits;
        }

        List<SkillTextEntry> findUnverifiedEntriesMatching(SkillSpec spec) {
            List<SkillTextEntry> hits = new ArrayList<>();
            for (SkillTextEntry entry : unverifiedEntries) {
                if (spec.pattern().matcher(entry.searchableText).find()) {
                    hits.add(entry);
                }
            }
            return hits;
        }

        private static String safe(String value) {
            return value == null ? "" : value;
        }
    }
}
