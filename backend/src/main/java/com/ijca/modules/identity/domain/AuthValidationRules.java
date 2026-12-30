package com.ijca.modules.identity.domain;

import com.ijca.shared.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

/**
 * Quy tắc kiểm tra dữ liệu đầu vào và tiện ích mã hóa/băm thuần domain cho xác thực & quyền dữ liệu (Sprint S1).
 */
public final class AuthValidationRules {

    public static final int PASSWORD_MIN_LENGTH = 12;
    public static final int PASSWORD_MAX_LENGTH = 128;
    public static final int GRANT_SOURCES_MIN = 1;
    public static final int GRANT_SOURCES_MAX = 8;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");
    private static final Pattern OTP_PATTERN = Pattern.compile("^[0-9]{6}$");
    private static final Set<String> SUPPORTED_LOCALES = Set.of("vi", "ja");
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private AuthValidationRules() {
    }

    public static String requireValidEmail(String email) {
        if (email == null || email.isBlank()) {
            throw validationError("email", "auth.validation.email_invalid");
        }
        String normalized = Account.normalizeEmail(email);
        if (normalized.length() > 254 || !EMAIL_PATTERN.matcher(normalized).matches()) {
            throw validationError("email", "auth.validation.email_invalid");
        }
        return normalized;
    }

    public static String requireValidPassword(String password) {
        if (password == null
                || password.length() < PASSWORD_MIN_LENGTH
                || password.length() > PASSWORD_MAX_LENGTH) {
            throw validationError("password", "auth.validation.password_length");
        }
        return password;
    }

    public static String requireValidLocale(String locale) {
        if (locale == null || !SUPPORTED_LOCALES.contains(locale.trim())) {
            throw validationError("locale", "auth.validation.locale_invalid");
        }
        return locale.trim();
    }

    public static String requireNonBlankField(String value, String fieldName, int maxLength, String messageKey) {
        if (value == null || value.isBlank() || value.trim().length() > maxLength) {
            throw validationError(fieldName, messageKey);
        }
        return value.trim();
    }

    public static String validateOptionalOtp(String otp) {
        if (otp == null || otp.isEmpty()) {
            return null;
        }
        String trimmed = otp.trim();
        if (!OTP_PATTERN.matcher(trimmed).matches()) {
            throw validationError("otp", "auth.validation.otp_invalid");
        }
        return trimmed;
    }

    public static List<UUID> requireValidGrantSources(List<String> rawSources) {
        if (rawSources == null || rawSources.size() < GRANT_SOURCES_MIN || rawSources.size() > GRANT_SOURCES_MAX) {
            throw validationError("sources", "grant.validation.sources_size");
        }
        LinkedHashSet<UUID> deduplicated = new LinkedHashSet<>();
        for (String raw : rawSources) {
            if (raw == null || raw.isBlank()) {
                throw validationError("sources", "grant.validation.sources_invalid_uuid");
            }
            try {
                deduplicated.add(UUID.fromString(raw.trim()));
            } catch (IllegalArgumentException ex) {
                throw validationError("sources", "grant.validation.sources_invalid_uuid");
            }
        }
        if (deduplicated.size() != rawSources.size()) {
            throw validationError("sources", "grant.validation.sources_duplicate");
        }
        return new ArrayList<>(deduplicated);
    }

    public static DataGrantDecision requireValidDecision(String rawDecision) {
        if (rawDecision == null || rawDecision.isBlank()) {
            throw validationError("decision", "grant.validation.decision_invalid");
        }
        try {
            return DataGrantDecision.valueOf(rawDecision.trim());
        } catch (IllegalArgumentException ex) {
            throw validationError("decision", "grant.validation.decision_invalid");
        }
    }

    public static void rejectUnknownFields(Set<String> unknownFields) {
        if (unknownFields != null && !unknownFields.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "UNKNOWN_FIELDS_NOT_ALLOWED",
                    "request.validation.unknown_fields",
                    new ArrayList<>(unknownFields),
                    false
            );
        }
    }

    public static String generateOpaqueToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static String sha256Hex(String raw) {
        if (raw == null) {
            return null;
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }

    private static ApiException validationError(String field, String messageKey) {
        return new ApiException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "VALIDATION_FAILED",
                messageKey,
                List.of(field),
                false
        );
    }
}
