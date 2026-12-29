package com.ijca.modules.career.api;

import java.util.UUID;

/**
 * Ảnh chụp chỉ-đọc của một bản ghi career_target phục vụ đối chiếu JD (T009, API-026, BR-033).
 * Cho biết mục tiêu này có còn là bản hiện hành (active) hay đã có bản mới hơn thay thế.
 */
public record CareerTargetSnapshot(
        UUID id,
        int rev,
        boolean active,
        UUID latestActiveTargetId,
        String roleCode,
        String level,
        String japaneseLevel,
        String goal
) {
    public boolean isSuperseded() {
        return !active || (latestActiveTargetId != null && !latestActiveTargetId.equals(id));
    }
}
