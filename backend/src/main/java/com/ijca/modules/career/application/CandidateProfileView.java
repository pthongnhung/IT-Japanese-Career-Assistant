package com.ijca.modules.career.application;

import com.ijca.modules.career.domain.CareerLevel;
import com.ijca.modules.career.domain.FactSourceType;
import com.ijca.modules.career.domain.JapaneseLevel;
import com.ijca.modules.career.domain.ProjectCategory;
import com.ijca.modules.identity.api.AccountIdentityView;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * DTO đọc tổng hợp hồ sơ hiện hành của đúng một chủ sở hữu (ownerId).
 */
public record CandidateProfileView(
        AccountIdentityView identity,
        CareerTargetView activeTarget,
        ProfileVersionView currentProfile,
        List<ProfileProjectView> projects,
        List<ProfileFactView> facts
) {
    public record CareerTargetView(
            UUID id,
            String roleCode,
            CareerLevel level,
            JapaneseLevel japaneseLevel,
            String goal,
            int rev,
            boolean active
    ) {
    }

    public record ProfileVersionView(
            UUID id,
            int rev,
            UUID targetId,
            UUID parentId,
            boolean current,
            String snapshot,
            Instant createdAt
    ) {
    }

    public record ProfileProjectView(
            UUID id,
            UUID profileVersionId,
            String projectKey,
            String name,
            ProjectCategory projectCategory,
            int teamSize,
            String roleName,
            String contribution,
            String result,
            String evidenceUrl,
            boolean confirmed
    ) {
    }

    public record ProfileFactView(
            UUID id,
            UUID profileVersionId,
            String field,
            String factKey,
            String value,
            FactSourceType sourceType,
            UUID sourceId,
            String locator,
            boolean confirmed
    ) {
    }
}
