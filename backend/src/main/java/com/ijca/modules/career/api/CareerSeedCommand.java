package com.ijca.modules.career.api;

import java.util.List;
import java.util.UUID;

/**
 * Dữ liệu đầu vào nạp mục tiêu, phiên bản hồ sơ và dự án mẫu (chỉ dùng cho local/test seeder).
 */
public record CareerSeedCommand(
        UUID ownerId,
        String roleCode,
        String level,
        String japaneseLevel,
        String goal,
        List<ProjectSeedItem> projects
) {
    public record ProjectSeedItem(
            String name,
            int teamSize,
            String contribution,
            String result
    ) {
    }
}
