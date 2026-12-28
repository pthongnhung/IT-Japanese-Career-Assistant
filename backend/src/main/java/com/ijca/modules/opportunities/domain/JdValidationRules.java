package com.ijca.modules.opportunities.domain;

import java.net.URI;

/**
 * Quy tắc kiểm tra thuần miền cho API-025 (POST /api/v1/job-descriptions).
 * - text: 50–30.000 ký tự Unicode (code points, khớp char_length của PostgreSQL), không chỉ chứa khoảng trắng.
 * - sourceUrl: tùy chọn; nếu có phải là HTTPS hợp lệ, chỉ lưu tham chiếu (BR-029).
 * - taskLang / feedbackLang: bắt buộc vi hoặc ja.
 */
public final class JdValidationRules {

    public static final int MIN_TEXT_LENGTH = 50;
    public static final int MAX_TEXT_LENGTH = 30_000;
    public static final int MAX_URL_LENGTH = 500;

    private JdValidationRules() {
    }

    public static int countCodePoints(String text) {
        if (text == null) {
            return 0;
        }
        return text.codePointCount(0, text.length());
    }

    public static boolean isValidJdText(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        int len = countCodePoints(text);
        return len >= MIN_TEXT_LENGTH && len <= MAX_TEXT_LENGTH;
    }

    public static boolean isValidOptionalHttpsUrl(String raw) {
        if (raw == null || raw.isEmpty()) {
            return true;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return false;
        }
        if (trimmed.length() > MAX_URL_LENGTH || !trimmed.startsWith("https://")) {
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

    public static boolean isValidLang(String lang) {
        return "vi".equals(lang) || "ja".equals(lang);
    }
}
