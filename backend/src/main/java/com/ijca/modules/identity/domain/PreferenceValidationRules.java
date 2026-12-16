package com.ijca.modules.identity.domain;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Quy tắc kiểm tra dữ liệu miền nghiệp vụ cho tùy chọn ngôn ngữ song ngữ (VI/JA)
 * và múi giờ IANA (FR-LANG-001, BR-009, BR-015, I18N-03).
 */
public final class PreferenceValidationRules {

    public static final Set<String> SUPPORTED_LANGUAGES = Set.of("vi", "ja");
    public static final int MAX_ZONE_LENGTH = 64;

    private static final Set<String> AVAILABLE_IANA_ZONES = ZoneId.getAvailableZoneIds();

    private PreferenceValidationRules() {
    }

    public static boolean isValidLanguage(String value) {
        return value != null && SUPPORTED_LANGUAGES.contains(value);
    }

    public static boolean isValidIanaZone(String zone) {
        if (zone == null || zone.isBlank() || zone.length() > MAX_ZONE_LENGTH) {
            return false;
        }
        // Không chấp nhận khoảng trắng thừa đầu/cuối và chỉ chấp nhận mã IANA TZDB thực tế
        // (từ chối offset cố định như +07:00 hoặc GMT+7 theo BR-015).
        if (!zone.equals(zone.trim())) {
            return false;
        }
        return AVAILABLE_IANA_ZONES.contains(zone);
    }

    public static List<String> findInvalidFields(
            String uiLang,
            String taskLang,
            String feedbackLang,
            String zone
    ) {
        List<String> invalidFields = new ArrayList<>();
        if (!isValidLanguage(uiLang)) {
            invalidFields.add("uiLang");
        }
        if (!isValidLanguage(taskLang)) {
            invalidFields.add("taskLang");
        }
        if (!isValidLanguage(feedbackLang)) {
            invalidFields.add("feedbackLang");
        }
        if (!isValidIanaZone(zone)) {
            invalidFields.add("zone");
        }
        return List.copyOf(invalidFields);
    }
}
