package com.ijca.modules.career.api;

import java.util.List;
import java.util.UUID;

/**
 * Ảnh chụp chỉ-đọc của một phiên bản hồ sơ (profile_version) cụ thể cùng toàn bộ dữ kiện,
 * dự án, kinh nghiệm và chứng chỉ thuộc đúng phiên bản đó để đối chiếu JD (T009, FR-JD-002).
 */
public record ProfileMatchSnapshot(
        UUID id,
        int rev,
        boolean current,
        UUID targetId,
        UUID latestCurrentProfileVersionId,
        List<ProfileProjectItem> projects,
        List<ProfileWorkExperienceItem> workExperiences,
        List<ProfileCertificationItem> certifications,
        List<ProfileFactItem> facts
) {
    public boolean isSuperseded() {
        return !current
                || (latestCurrentProfileVersionId != null && !latestCurrentProfileVersionId.equals(id));
    }
}
