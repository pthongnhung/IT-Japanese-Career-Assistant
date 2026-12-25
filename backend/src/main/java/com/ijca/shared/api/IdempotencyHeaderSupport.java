package com.ijca.shared.api;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import org.springframework.http.HttpStatus;

/**
 * Tiện ích kiểm tra header Idempotency-Key (16-128 ký tự) và băm SHA-256 nội dung chuẩn hóa (SRS Ch. 16).
 */
public final class IdempotencyHeaderSupport {

    private static final int KEY_MIN_LENGTH = 16;
    private static final int KEY_MAX_LENGTH = 128;

    private IdempotencyHeaderSupport() {
    }

    public static String requireValidKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_IDEMPOTENCY_KEY",
                    "idempotency.key.required",
                    List.of("Idempotency-Key"),
                    false
            );
        }
        String trimmed = idempotencyKey.trim();
        if (trimmed.length() < KEY_MIN_LENGTH || trimmed.length() > KEY_MAX_LENGTH) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_IDEMPOTENCY_KEY",
                    "idempotency.key.invalid_length",
                    List.of("Idempotency-Key"),
                    false
            );
        }
        return trimmed;
    }

    public static String sha256Canonical(String... parts) {
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                builder.append('\u001F');
            }
            String part = parts[i] == null ? "" : parts[i];
            builder.append(part.length()).append(':').append(part);
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(builder.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
        }
    }
}
