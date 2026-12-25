package com.ijca.modules.career.domain;

import java.util.Locale;
import java.util.Optional;

/**
 * Trạng thái chứng chỉ theo FR-PRO-002 và TC-024:
 * Phân biệt rõ chứng chỉ đã đạt, đang chờ kết quả / dự thi và dự kiến.
 * Chỉ ACHIEVED (khi đã được chủ hồ sơ xác nhận) mới được liệt kê trong dữ kiện đã đạt.
 */
public enum CertificationStatus {
    ACHIEVED,
    AWAITING_RESULT,
    PLANNED;

    public static Optional<CertificationStatus> fromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (CertificationStatus status : values()) {
            if (status.name().equals(normalized)) {
                return Optional.of(status);
            }
        }
        return Optional.empty();
    }
}
