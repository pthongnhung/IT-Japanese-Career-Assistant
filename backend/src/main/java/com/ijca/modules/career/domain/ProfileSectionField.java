package com.ijca.modules.career.domain;

import java.util.Locale;
import java.util.Optional;

/**
 * Các nhóm mục hồ sơ chuẩn theo FR-PRO-002 (liên hệ, học vấn, kinh nghiệm, kỹ năng,
 * công nghệ, chứng chỉ, dự án, GitHub và portfolio).
 * PROJECT và WORK_EXPERIENCE tách biệt tuyệt đối (TC-023).
 */
public enum ProfileSectionField {
    PROJECT,
    CERTIFICATION,
    WORK_EXPERIENCE,
    EDUCATION,
    SKILL,
    TECHNOLOGY,
    CONTACT,
    GITHUB,
    PORTFOLIO,
    SUMMARY;

    public static Optional<ProfileSectionField> fromRaw(String raw) {
        if (raw == null || raw.isBlank()) {
            return Optional.empty();
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        for (ProfileSectionField field : values()) {
            if (field.name().equals(normalized)) {
                return Optional.of(field);
            }
        }
        return Optional.empty();
    }
}
