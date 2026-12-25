package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

@Schema(description = "Dự án học tập, cá nhân hoặc nhóm (tách biệt hoàn toàn khỏi kinh nghiệm đi làm - TC-023)")
public record ProfileProjectItem(
        UUID id,
        String projectKey,
        String name,
        String projectCategory,
        int teamSize,
        String roleName,
        String contribution,
        String result,
        String evidenceUrl,
        String startDate,
        String endDate,
        List<String> technologies,
        boolean confirmed,
        String locator
) {
}
