package com.ijca.modules.career.domain;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

/**
 * Quy tắc kiểm tra thuần miền cho hồ sơ và dữ kiện (FR-PRO-002, BR-007, BR-015, BR-031).
 * Độc lập hoàn toàn với tầng api/application/infrastructure.
 */
public final class ProfileValidationRules {

    public static final int MAX_SECTIONS = 100;
    public static final int MAX_CONFIRMED_IDS = 100;
    public static final int MAX_PROJECT_NAME_LENGTH = 200;
    public static final int MAX_ROLE_NAME_LENGTH = 120;
    public static final int MAX_CONTRIBUTION_LENGTH = 2000;
    public static final int MAX_RESULT_LENGTH = 1000;
    public static final int MAX_URL_LENGTH = 500;
    public static final int MAX_LOCATOR_LENGTH = 255;
    public static final int MAX_KEY_LENGTH = 120;
    public static final int MAX_TEAM_SIZE = 500;

    private static final DateTimeFormatter YEAR_MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    private ProfileValidationRules() {
    }

    public static boolean isValidHttpsUrl(String raw) {
        if (raw == null) {
            return false;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_URL_LENGTH || !trimmed.startsWith("https://")) {
            return false;
        }
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (Character.isWhitespace(ch) || Character.isISOControl(ch)) {
                return false;
            }
        }
        try {
            URI uri = URI.create(trimmed);
            String host = uri.getHost();
            return "https".equalsIgnoreCase(uri.getScheme())
                    && host != null
                    && !host.isBlank()
                    && host.contains(".");
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Phân tích ngày địa phương theo BR-015 (không tự đoán múi giờ):
     * Hỗ trợ YYYY-MM-DD hoặc YYYY-MM.
     */
    public static Optional<LocalDate> parseLocalDate(String raw, boolean endOfMonthIfYearMonth) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String trimmed = raw.trim();
        if (trimmed.matches("^\\d{4}-\\d{2}-\\d{2}$")) {
            try {
                return Optional.of(LocalDate.parse(trimmed, DateTimeFormatter.ISO_LOCAL_DATE));
            } catch (DateTimeParseException ex) {
                return Optional.empty();
            }
        }
        if (trimmed.matches("^\\d{4}-\\d{2}$")) {
            try {
                YearMonth ym = YearMonth.parse(trimmed, YEAR_MONTH_FORMAT);
                return Optional.of(endOfMonthIfYearMonth ? ym.atEndOfMonth() : ym.atDay(1));
            } catch (DateTimeParseException ex) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    public static boolean isValidDateRange(String startDateRaw, String endDateRaw) {
        boolean hasStart = startDateRaw != null && !startDateRaw.isBlank();
        boolean hasEnd = endDateRaw != null && !endDateRaw.isBlank();

        Optional<LocalDate> start = hasStart ? parseLocalDate(startDateRaw, false) : Optional.empty();
        Optional<LocalDate> end = hasEnd ? parseLocalDate(endDateRaw, true) : Optional.empty();

        if (hasStart && start.isEmpty()) {
            return false;
        }
        if (hasEnd && end.isEmpty()) {
            return false;
        }
        if (start.isPresent() && end.isPresent()) {
            // Với dạng YYYY-MM giống nhau (ví dụ 2025-09 đến 2025-09), start = 01 và end = 30 -> hợp lệ.
            // Nếu end YYYY-MM trước start YYYY-MM (ví dụ 2025-08 < 2025-09) -> end = 2025-08-31 < 2025-09-01 -> không hợp lệ.
            return !end.get().isBefore(start.get());
        }
        return true;
    }

    public static Optional<ProjectCategory> parseProjectCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (ProjectCategory category : ProjectCategory.values()) {
            if (category.name().equals(normalized)) {
                return Optional.of(category);
            }
        }
        return Optional.empty();
    }

    public static String normalizeKey(String explicitKey, String fallbackSeed, String prefix) {
        String candidate = explicitKey != null && !explicitKey.isBlank() ? explicitKey : fallbackSeed;
        String slug = slugifyAscii(candidate);
        if (slug.isEmpty()) {
            slug = prefix + "-" + shortHash(candidate != null ? candidate.trim() : prefix);
        }
        if (slug.length() > MAX_KEY_LENGTH) {
            String suffix = "-" + shortHash(slug);
            slug = slug.substring(0, MAX_KEY_LENGTH - suffix.length()) + suffix;
        }
        return slug;
    }

    public static String slugifyAscii(String input) {
        if (input == null || input.isBlank()) {
            return "";
        }
        String normalized = Normalizer.normalize(input.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        return normalized;
    }

    private static String shortHash(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes, 0, 6);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
