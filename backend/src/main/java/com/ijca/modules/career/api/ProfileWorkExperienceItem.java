package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "Kinh nghiệm làm việc chính thức (không bao giờ tự sinh từ dự án học tập/nhóm - TC-023)")
public record ProfileWorkExperienceItem(
        UUID id,
        String factKey,
        String company,
        String role,
        String startDate,
        String endDate,
        String description,
        String evidenceUrl,
        boolean confirmed,
        String locator
) {
}
