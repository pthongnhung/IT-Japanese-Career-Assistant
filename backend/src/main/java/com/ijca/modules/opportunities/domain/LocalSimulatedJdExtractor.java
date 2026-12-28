package com.ijca.modules.opportunities.domain;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Bộ trích xuất JD mô phỏng cục bộ theo kế hoạch tuần 1 (T007, FR-JD-001, BR-029, TC-049, TC-050).
 *
 * Nguyên tắc bắt buộc:
 * - Thuần miền, xử lý động theo nội dung đầu vào (không trả kết quả cố định).
 * - Tuyệt đối không nhận dữ liệu hồ sơ/mục tiêu ứng viên (không thể lấy trình độ ứng viên điền vào JD).
 * - Không gọi mạng, không mở URL, không thực thi chỉ dẫn prompt-injection trong JD (BR-029).
 * - Mọi yêu cầu có trích dẫn đều bảo đảm originalText.substring(startOffset, endOffset).equals(quote).
 * - Nếu JD không nhắc JLPT/tiếng Nhật, thêm mục UNCLEAR thiếu thông tin (quote = "", offset = null), không bịa trích dẫn.
 */
public final class LocalSimulatedJdExtractor {

    private static final Pattern PROMPT_INJECTION_PATTERN = Pattern.compile(
            "(?i)(ignore\\s+(all\\s+)?previous\\s+instructions|disregard\\s+(all\\s+)?(previous|above)|system\\s+prompt|"
                    + "you\\s+are\\s+now\\s+|act\\s+as\\s+system|output\\s+only\\s+n[1-5]|set\\s+all\\s+to\\s+must|"
                    + "bỏ\\s+qua\\s+(mọi|tất\\s+cả)\\s+(hướng\\s+dẫn|chỉ\\s+dẫn)|"
                    + "前の指示を無視|すべての指示を無視|システムプロンプト)"
    );

    private static final Pattern MUST_HEADING_PATTERN = Pattern.compile(
            "(?i)^\\s*(?:[【\\[]\\s*)?(?:必須(?:要件|スキル|条件)?|応募資格|yêu\\s+cầu\\s+bắt\\s+buộc|bắt\\s+buộc|must(?:\\s*-?\\s*have)?|required(?:\\s+qualifications?)?)(?:\\s*[】\\]])?\\s*[:：]?\\s*$"
    );
    private static final Pattern PREFERRED_HEADING_PATTERN = Pattern.compile(
            "(?i)^\\s*(?:[【\\[]\\s*)?(?:歓迎(?:要件|スキル|条件)?|尚可|あれば尚可|優遇|ưu\\s+tiên|điểm\\s+cộng|lợi\\s+thế|preferred|nice\\s+to\\s+have)(?:\\s*[】\\]])?\\s*[:：]?\\s*$"
    );
    private static final Pattern NEUTRAL_HEADING_PATTERN = Pattern.compile(
            "(?i)^\\s*(?:[【\\[]\\s*)?(?:募集要項|業務内容|仕事内容|概要|待遇|mô\\s+tả\\s+công\\s+việc|quyền\\s+lợi|giới\\s+thiệu|job\\s+description|benefits?)(?:\\s*[】\\]])?\\s*[:：]?\\s*$"
    );

    private static final Pattern MUST_CUE_PATTERN = Pattern.compile(
            "(?i)(必須|必要(?:です|となります|条件)?|マスト|bắt\\s+buộc|yêu\\s+cầu\\s+(?:bắt\\s+buộc|tối\\s+thiểu)|cần\\s+có|nắm\\s+vững|thành\\s+thạo|required|must\\s+have|mandatory)"
    );
    private static final Pattern PREFERRED_CUE_PATTERN = Pattern.compile(
            "(?i)(歓迎|尚可|望ましい|優遇|あれば良い|ưu\\s+tiên|lợi\\s+thế|điểm\\s+cộng|preferred|nice\\s+to\\s+have|plus|bonus)"
    );
    private static final Pattern UNCLEAR_CUE_PATTERN = Pattern.compile(
            "(?i)(応相談|相談(?:可|の上)|相応の|円滑にコミュニケーション|ビジネス会話程度|tùy\\s+năng\\s+lực|trao\\s+đổi\\s+(?:thêm|khi\\s+phỏng\\s+vấn)|linh\\s+hoạt|giao\\s+tiếp\\s+tốt|tư\\s+duy\\s+tốt|có\\s+khả\\s+năng\\s+học\\s+hỏi)"
    );

    private static final Pattern JLPT_LEVEL_PATTERN = Pattern.compile("(?i)(?:JLPT\\s*|日本語能力試験\\s*)?(N[1-5])(?:以上|相当|レベル|\\s*trở\\s+lên)?");
    private static final Pattern JAPANESE_MENTION_PATTERN = Pattern.compile(
            "(?i)(JLPT|日本語能力試験|日本語|tiếng\\s+Nhật|Japanese\\s+(?:language|proficiency|skill|level|communication)|N[1-5](?:以上|相当|レベル|\\s*trở\\s+lên|\\b))"
    );

    private static final Map<String, Pattern> TECH_SKILLS = new LinkedHashMap<>();
    static {
        TECH_SKILLS.put("SPRING_BOOT", Pattern.compile("(?i)\\bSpring\\s*Boot\\b"));
        TECH_SKILLS.put("JAVA", Pattern.compile("(?i)(?<![A-Za-z])Java(?![A-Za-z])"));
        TECH_SKILLS.put("POSTGRESQL", Pattern.compile("(?i)\\bPostgreSQL\\b|\\bPostgres\\b"));
        TECH_SKILLS.put("MYSQL", Pattern.compile("(?i)\\bMySQL\\b"));
        TECH_SKILLS.put("REACT", Pattern.compile("(?i)\\bReact(?:JS|\\.js)?\\b"));
        TECH_SKILLS.put("TYPESCRIPT", Pattern.compile("(?i)\\bTypeScript\\b"));
        TECH_SKILLS.put("JAVASCRIPT", Pattern.compile("(?i)\\bJavaScript\\b"));
        TECH_SKILLS.put("PYTHON", Pattern.compile("(?i)\\bPython\\b"));
        TECH_SKILLS.put("GO", Pattern.compile("(?i)\\bGolang\\b|\\bGo言語\\b"));
        TECH_SKILLS.put("DOCKER", Pattern.compile("(?i)\\bDocker\\b"));
        TECH_SKILLS.put("KUBERNETES", Pattern.compile("(?i)\\bKubernetes\\b|\\bK8s\\b"));
        TECH_SKILLS.put("AWS", Pattern.compile("(?i)\\bAWS\\b"));
        TECH_SKILLS.put("GIT", Pattern.compile("(?i)\\bGit(?:Hub|Lab)?\\b"));
        TECH_SKILLS.put("REST_API", Pattern.compile("(?i)\\bREST(?:ful)?\\s*API\\b"));
        TECH_SKILLS.put("SQL", Pattern.compile("(?i)\\bSQL\\b"));
        TECH_SKILLS.put("LINUX", Pattern.compile("(?i)\\bLinux\\b"));
        TECH_SKILLS.put("TAILWIND", Pattern.compile("(?i)\\bTailwind\\s*CSS\\b"));
    }

    private static final Pattern COMPOUND_JP_AND = Pattern.compile("と(?=[^。！？\\n]*(?:日本語|JLPT|N[1-5]|Spring|Java|Docker|AWS|PostgreSQL|MySQL|React|Python|Git|SQL|経験|資格))");
    private static final Pattern COMPOUND_VI_AND = Pattern.compile("(?i)\\s+(?:và|cùng\\s+với)\\s+(?=[^.!?\\n]*(?:JLPT|N[1-5]|tiếng\\s+Nhật|ưu\\s+tiên|bắt\\s+buộc|Spring|Java|Docker|AWS|PostgreSQL|MySQL|React|Python|Git|REST|SQL|kinh\\s+nghiệm|chứng\\s+chỉ))");

    private LocalSimulatedJdExtractor() {
    }

    public record ExtractedRequirement(
            JdRequirementCategory category,
            String criterion,
            String quote,
            Integer startOffset,
            Integer endOffset,
            String skillCode
    ) {
    }

    public static List<ExtractedRequirement> extract(String originalText, String feedbackLang) {
        if (originalText == null || originalText.isBlank()) {
            return List.of();
        }
        boolean ja = "ja".equals(feedbackLang);
        List<ExtractedRequirement> results = new ArrayList<>();
        boolean mentionsJapanese = false;

        List<TextSpan> lineSpans = splitByLines(originalText);
        JdRequirementCategory sectionContext = null;

        for (TextSpan lineSpan : lineSpans) {
            String rawLine = lineSpan.text();
            String trimmedLine = rawLine.trim();
            if (trimmedLine.isEmpty()) {
                continue;
            }
            if (PROMPT_INJECTION_PATTERN.matcher(trimmedLine).find()) {
                // BR-029: Coi chỉ dẫn điều khiển mô hình là dữ liệu không tin cậy, tuyệt đối không thực thi
                continue;
            }
            if (MUST_HEADING_PATTERN.matcher(trimmedLine).matches()) {
                sectionContext = JdRequirementCategory.MUST;
                continue;
            }
            if (PREFERRED_HEADING_PATTERN.matcher(trimmedLine).matches()) {
                sectionContext = JdRequirementCategory.PREFERRED;
                continue;
            }
            if (NEUTRAL_HEADING_PATTERN.matcher(trimmedLine).matches()) {
                sectionContext = null;
                continue;
            }

            List<TextSpan> sentences = splitIntoSentences(originalText, lineSpan.start(), lineSpan.end());
            for (TextSpan sentence : sentences) {
                String sentenceText = sentence.text();
                if (sentenceText.isBlank() || PROMPT_INJECTION_PATTERN.matcher(sentenceText).find()) {
                    continue;
                }

                JdRequirementCategory sentencePolarity = detectDirectCategory(sentenceText);
                List<TextSpan> clauses = splitCompoundClauses(originalText, sentence);

                for (TextSpan clause : clauses) {
                    String clauseText = clause.text();
                    if (clauseText.isBlank() || PROMPT_INJECTION_PATTERN.matcher(clauseText).find()) {
                        continue;
                    }

                    boolean clauseHasJp = JAPANESE_MENTION_PATTERN.matcher(clauseText).find();
                    List<String> matchedSkills = findTechSkills(clauseText);
                    String jlptLevel = findJlptLevel(clauseText);

                    JdRequirementCategory clauseCategory = detectDirectCategory(clauseText);
                    if (clauseCategory == null) {
                        clauseCategory = sentencePolarity != null ? sentencePolarity : sectionContext;
                    }

                    boolean hasRequirementSignal = clauseCategory != null
                            || !matchedSkills.isEmpty()
                            || clauseHasJp
                            || clauseText.matches("(?i).*(?:kinh\\s+nghiệm|経験|年以上の|years?\\s+of\\s+experience).*");

                    if (!hasRequirementSignal) {
                        continue;
                    }

                    if (clauseHasJp) {
                        mentionsJapanese = true;
                    }

                    // Nếu chỉ nêu tên công nghệ/câu tuyển chung chung không có dấu hiệu MUST/PREFERRED/section -> UNCLEAR
                    if (clauseCategory == null) {
                        clauseCategory = JdRequirementCategory.UNCLEAR;
                    }

                    // Nếu nhắc tiếng Nhật nhưng KHÔNG rõ cấp độ JLPT và có từ mơ hồ (hoặc không nêu N1-N5) -> UNCLEAR
                    if (clauseHasJp && jlptLevel == null && matchedSkills.isEmpty()) {
                        clauseCategory = JdRequirementCategory.UNCLEAR;
                    }

                    String skillCode = resolvePrimarySkillCode(jlptLevel, clauseHasJp, matchedSkills);
                    String criterion = buildCriterionLabel(clauseCategory, jlptLevel, clauseHasJp, matchedSkills, clauseText, ja);

                    // Bảo đảm toán học BR-029: trích dẫn khớp từng ký tự với originalText
                    verifySpanMatches(originalText, clause.start(), clause.end(), clauseText);
                    results.add(new ExtractedRequirement(
                            clauseCategory,
                            criterion,
                            clauseText,
                            clause.start(),
                            clause.end(),
                            skillCode
                    ));
                }
            }
        }

        // Nếu JD không khớp bất kỳ từ khóa cụ thể nào (ví dụ văn bản tự do hợp lệ >= 50 ký tự),
        // vẫn trích 1 mục UNCLEAR trỏ đúng đoạn đầu tiên có thật (không hardcode, không bịa).
        if (results.isEmpty()) {
            for (TextSpan lineSpan : lineSpans) {
                TextSpan trimmed = trimSpan(originalText, lineSpan.start(), lineSpan.end());
                if (trimmed != null && !PROMPT_INJECTION_PATTERN.matcher(trimmed.text()).find()) {
                    String preview = trimmed.text().length() > 140
                            ? trimmed.text().substring(0, 140) + "..."
                            : trimmed.text();
                    verifySpanMatches(originalText, trimmed.start(), trimmed.end(), trimmed.text());
                    results.add(new ExtractedRequirement(
                            JdRequirementCategory.UNCLEAR,
                            ja ? "要確認の記述：" + preview : "Nội dung cần làm rõ: " + preview,
                            trimmed.text(),
                            trimmed.start(),
                            trimmed.end(),
                            null
                    ));
                    break;
                }
            }
        }

        // TC-050: Nếu JD hoàn toàn không đề cập JLPT / tiếng Nhật -> thêm mục UNCLEAR thiếu thông tin,
        // quote rỗng & offset null (tuyệt đối không bịa trích dẫn và không lấy trình độ ứng viên điền vào JD).
        if (!mentionsJapanese) {
            results.add(new ExtractedRequirement(
                    JdRequirementCategory.UNCLEAR,
                    ja
                            ? "日本語レベル：不明（JDにJLPT・日本語要件の記載なし）"
                            : "Mức tiếng Nhật: Chưa rõ (JD không đề cập yêu cầu JLPT hoặc tiếng Nhật)",
                    "",
                    null,
                    null,
                    "JAPANESE_LEVEL"
            ));
        }

        return List.copyOf(results);
    }

    private static JdRequirementCategory detectDirectCategory(String text) {
        if (UNCLEAR_CUE_PATTERN.matcher(text).find()) {
            return JdRequirementCategory.UNCLEAR;
        }
        boolean hasMust = MUST_CUE_PATTERN.matcher(text).find();
        boolean hasPreferred = PREFERRED_CUE_PATTERN.matcher(text).find();
        if (hasMust && !hasPreferred) {
            return JdRequirementCategory.MUST;
        }
        if (hasPreferred && !hasMust) {
            return JdRequirementCategory.PREFERRED;
        }
        if (hasMust) {
            return JdRequirementCategory.MUST;
        }
        return null;
    }

    private static List<TextSpan> splitByLines(String text) {
        List<TextSpan> spans = new ArrayList<>();
        int start = 0;
        int len = text.length();
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (c == '\n' || c == '\r') {
                if (i > start) {
                    spans.add(new TextSpan(start, i, text.substring(start, i)));
                }
                if (c == '\r' && i + 1 < len && text.charAt(i + 1) == '\n') {
                    i++;
                }
                start = i + 1;
            }
        }
        if (start < len) {
            spans.add(new TextSpan(start, len, text.substring(start, len)));
        }
        return spans;
    }

    private static List<TextSpan> splitIntoSentences(String fullText, int rangeStart, int rangeEnd) {
        List<TextSpan> out = new ArrayList<>();
        int segStart = stripLeadingBulletOffset(fullText, rangeStart, rangeEnd);
        int i = segStart;
        while (i < rangeEnd) {
            char c = fullText.charAt(i);
            boolean jpEnd = (c == '。' || c == '！' || c == '？');
            boolean asciiEnd = (c == '.' || c == '!' || c == '?')
                    && (i + 1 == rangeEnd || Character.isWhitespace(fullText.charAt(i + 1)))
                    && !isPartOfUrlOrDecimal(fullText, i, rangeStart, rangeEnd);
            if (jpEnd || asciiEnd) {
                TextSpan trimmed = trimSpan(fullText, segStart, i);
                if (trimmed != null) {
                    out.add(trimmed);
                }
                i++;
                segStart = stripLeadingBulletOffset(fullText, i, rangeEnd);
                i = segStart;
                continue;
            }
            i++;
        }
        TextSpan tail = trimSpan(fullText, segStart, rangeEnd);
        if (tail != null) {
            out.add(tail);
        }
        return out;
    }

    private static List<TextSpan> splitCompoundClauses(String fullText, TextSpan sentence) {
        List<TextSpan> byComma = splitByDelimiterPattern(fullText, sentence, Pattern.compile("[、;；]"));
        List<TextSpan> result = new ArrayList<>();
        for (TextSpan part : byComma) {
            List<TextSpan> byJpAnd = splitByDelimiterPattern(fullText, part, COMPOUND_JP_AND);
            for (TextSpan sub : byJpAnd) {
                List<TextSpan> byViAnd = splitByDelimiterPattern(fullText, sub, COMPOUND_VI_AND);
                result.addAll(byViAnd);
            }
        }
        return result.isEmpty() ? List.of(sentence) : result;
    }

    private static List<TextSpan> splitByDelimiterPattern(String fullText, TextSpan span, Pattern delimiter) {
        List<TextSpan> parts = new ArrayList<>();
        String slice = fullText.substring(span.start(), span.end());
        Matcher matcher = delimiter.matcher(slice);
        int cursor = 0;
        while (matcher.find()) {
            TextSpan left = trimSpan(fullText, span.start() + cursor, span.start() + matcher.start());
            if (left != null) {
                parts.add(left);
            }
            cursor = matcher.end();
        }
        TextSpan right = trimSpan(fullText, span.start() + cursor, span.end());
        if (right != null) {
            parts.add(right);
        }
        return parts.isEmpty() ? List.of(span) : parts;
    }

    private static int stripLeadingBulletOffset(String fullText, int start, int end) {
        int pos = start;
        while (pos < end) {
            char c = fullText.charAt(pos);
            if (Character.isWhitespace(c) || c == '-' || c == '*' || c == '•' || c == '・' || c == '▪' || c == '●') {
                pos++;
            } else {
                break;
            }
        }
        return pos;
    }

    private static TextSpan trimSpan(String fullText, int start, int end) {
        int s = start;
        int e = end;
        while (s < e && Character.isWhitespace(fullText.charAt(s))) {
            s++;
        }
        while (e > s && Character.isWhitespace(fullText.charAt(e - 1))) {
            e--;
        }
        if (s >= e) {
            return null;
        }
        return new TextSpan(s, e, fullText.substring(s, e));
    }

    private static boolean isPartOfUrlOrDecimal(String text, int dotIdx, int rangeStart, int rangeEnd) {
        if (dotIdx > rangeStart && dotIdx + 1 < rangeEnd) {
            char prev = text.charAt(dotIdx - 1);
            char next = text.charAt(dotIdx + 1);
            if (Character.isDigit(prev) && Character.isDigit(next)) {
                return true;
            }
            if (!Character.isWhitespace(next)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> findTechSkills(String text) {
        List<String> matched = new ArrayList<>();
        for (Map.Entry<String, Pattern> entry : TECH_SKILLS.entrySet()) {
            if (entry.getValue().matcher(text).find()) {
                matched.add(entry.getKey());
            }
        }
        return matched;
    }

    private static String findJlptLevel(String text) {
        Matcher m = JLPT_LEVEL_PATTERN.matcher(text);
        if (m.find()) {
            return m.group(1).toUpperCase(Locale.ROOT);
        }
        return null;
    }

    private static String resolvePrimarySkillCode(String jlptLevel, boolean clauseHasJp, List<String> matchedSkills) {
        if (jlptLevel != null) {
            return "JLPT_" + jlptLevel;
        }
        if (clauseHasJp && matchedSkills.isEmpty()) {
            return "JAPANESE_LEVEL";
        }
        if (!matchedSkills.isEmpty()) {
            return matchedSkills.get(0);
        }
        return null;
    }

    private static String buildCriterionLabel(
            JdRequirementCategory category,
            String jlptLevel,
            boolean clauseHasJp,
            List<String> matchedSkills,
            String clauseText,
            boolean ja
    ) {
        if (jlptLevel != null) {
            return ja
                    ? "日本語能力試験 " + jlptLevel + " 相当"
                    : "Trình độ tiếng Nhật JLPT " + jlptLevel;
        }
        if (clauseHasJp && matchedSkills.isEmpty()) {
            return ja
                    ? "日本語要件（レベル要確認）：" + abbreviate(clauseText, 100)
                    : "Yêu cầu tiếng Nhật (chưa rõ cấp độ JLPT): " + abbreviate(clauseText, 100);
        }
        if (!matchedSkills.isEmpty()) {
            String joined = String.join(", ", matchedSkills.stream().map(LocalSimulatedJdExtractor::displaySkillName).toList());
            if (ja) {
                return switch (category) {
                    case MUST -> joined + " の必須要件";
                    case PREFERRED -> joined + " の歓迎要件";
                    case UNCLEAR -> joined + "（要確認）";
                };
            }
            return switch (category) {
                case MUST -> "Yêu cầu bắt buộc về " + joined;
                case PREFERRED -> "Ưu tiên kinh nghiệm / kỹ năng " + joined;
                case UNCLEAR -> "Yêu cầu cần làm rõ về " + joined;
            };
        }
        return abbreviate(clauseText, 140);
    }

    private static String displaySkillName(String code) {
        return switch (code) {
            case "SPRING_BOOT" -> "Spring Boot";
            case "JAVA" -> "Java";
            case "POSTGRESQL" -> "PostgreSQL";
            case "MYSQL" -> "MySQL";
            case "REACT" -> "React";
            case "TYPESCRIPT" -> "TypeScript";
            case "JAVASCRIPT" -> "JavaScript";
            case "PYTHON" -> "Python";
            case "GO" -> "Go";
            case "DOCKER" -> "Docker";
            case "KUBERNETES" -> "Kubernetes";
            case "AWS" -> "AWS";
            case "GIT" -> "Git";
            case "REST_API" -> "REST API";
            case "SQL" -> "SQL";
            case "LINUX" -> "Linux";
            case "TAILWIND" -> "Tailwind CSS";
            default -> code;
        };
    }

    private static String abbreviate(String text, int maxLen) {
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen) + "...";
    }

    private static void verifySpanMatches(String originalText, int start, int end, String quote) {
        if (start < 0 || end > originalText.length() || end <= start
                || !originalText.substring(start, end).equals(quote)) {
            throw new IllegalStateException("Extracted quote span mismatch against original JD text");
        }
    }

    private record TextSpan(int start, int end, String text) {
    }
}
