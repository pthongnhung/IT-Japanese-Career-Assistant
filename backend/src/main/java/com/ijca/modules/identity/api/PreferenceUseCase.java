package com.ijca.modules.identity.api;

import java.util.UUID;

/**
 * Cổng nghiệp vụ công khai của module identity cho quản lý tùy chọn ngôn ngữ và múi giờ (FR-LANG-001).
 */
public interface PreferenceUseCase {

    /**
     * Đọc bộ tùy chọn đã lưu của đúng chủ sở hữu (AUX-005).
     */
    PreferencesResult getPreferences(UUID ownerId);

    /**
     * Tạo mới (với If-None-Match: *) hoặc cập nhật (với If-Match: "vN") bộ 4 tùy chọn độc lập (API-010).
     */
    PreferencesResult updatePreferences(
            UUID ownerId,
            UpdatePreferencesRequest request,
            String idempotencyKey,
            String ifMatch,
            String ifNoneMatch
    );
}
