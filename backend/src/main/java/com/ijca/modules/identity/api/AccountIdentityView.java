package com.ijca.modules.identity.api;

import com.ijca.modules.identity.domain.AccountStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * DTO công khai của module identity chia sẻ cho các module khác.
 * Không bao giờ chứa passwordHash.
 */
public record AccountIdentityView(
        UUID ownerId,
        String email,
        AccountStatus status,
        Instant verifiedAt,
        String uiLang,
        String taskLang,
        String feedbackLang,
        String zone,
        Integer preferenceRev
) {
    /**
     * Trả về true khi tài khoản ở trạng thái ACTIVE và đã xác minh email (verifiedAt != null).
     * Giúp các module khác kiểm tra điều kiện tài khoản mà không cần import AccountStatus nội bộ.
     */
    public boolean isVerifiedActive() {
        return status == AccountStatus.ACTIVE && verifiedAt != null;
    }
}
