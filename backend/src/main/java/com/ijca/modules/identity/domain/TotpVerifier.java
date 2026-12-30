package com.ijca.modules.identity.domain;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.Locale;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Bộ tạo và xác minh mã TOTP 6 chữ số chuẩn RFC 6238 (HMAC-SHA1, chu kỳ 30 giây, cửa sổ +-1 bước).
 * Thuần Java không phụ thuộc thư viện ngoài, dùng cho MFA tài khoản quản trị (T029 / API-003).
 */
public final class TotpVerifier {

    public static final long STEP_SECONDS = 30L;
    private static final int DIGITS = 6;
    private static final int MODULO = 1_000_000;
    private static final String BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private TotpVerifier() {
    }

    public static String generateCode(String base32Secret, Instant instant) {
        long timeStep = Math.floorDiv(instant.getEpochSecond(), STEP_SECONDS);
        return generateCodeForStep(base32Secret, timeStep);
    }

    public static String generateCodeForStep(String base32Secret, long timeStep) {
        byte[] key = decodeBase32(base32Secret);
        byte[] counter = ByteBuffer.allocate(8).putLong(timeStep).array();
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(key, "HmacSHA1"));
            byte[] hash = mac.doFinal(counter);
            int offset = hash[hash.length - 1] & 0x0F;
            int binary = ((hash[offset] & 0x7F) << 24)
                    | ((hash[offset + 1] & 0xFF) << 16)
                    | ((hash[offset + 2] & 0xFF) << 8)
                    | (hash[offset + 3] & 0xFF);
            int otp = binary % MODULO;
            return String.format(Locale.ROOT, "%0" + DIGITS + "d", otp);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("TOTP HmacSHA1 failed", ex);
        }
    }

    /**
     * Trả về timeStep khớp nếu mã OTP hợp lệ trong cửa sổ [t-1, t, t+1], giúp ghi nhận chống phát lại.
     */
    public static OptionalLong verifyAndMatchStep(String base32Secret, String candidateOtp, Instant now) {
        if (base32Secret == null || base32Secret.isBlank() || candidateOtp == null || candidateOtp.length() != DIGITS) {
            return OptionalLong.empty();
        }
        long currentStep = Math.floorDiv(now.getEpochSecond(), STEP_SECONDS);
        for (long delta = -1; delta <= 1; delta++) {
            long step = currentStep + delta;
            String expected = generateCodeForStep(base32Secret, step);
            if (constantTimeEquals(expected, candidateOtp)) {
                return OptionalLong.of(step);
            }
        }
        return OptionalLong.empty();
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a.length() != b.length()) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < a.length(); i++) {
            diff |= a.charAt(i) ^ b.charAt(i);
        }
        return diff == 0;
    }

    static byte[] decodeBase32(String input) {
        String normalized = input.trim().replace("=", "").replace(" ", "").toUpperCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Base32 secret must not be empty");
        }
        int buffer = 0;
        int bitsLeft = 0;
        byte[] result = new byte[(normalized.length() * 5) / 8];
        int index = 0;
        for (int i = 0; i < normalized.length(); i++) {
            int val = BASE32_ALPHABET.indexOf(normalized.charAt(i));
            if (val < 0) {
                throw new IllegalArgumentException("Invalid Base32 character");
            }
            buffer = (buffer << 5) | val;
            bitsLeft += 5;
            if (bitsLeft >= 8) {
                bitsLeft -= 8;
                result[index++] = (byte) ((buffer >> bitsLeft) & 0xFF);
            }
        }
        return result;
    }
}
