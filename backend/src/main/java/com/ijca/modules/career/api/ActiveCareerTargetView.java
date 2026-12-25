package com.ijca.modules.career.api;

import java.util.UUID;

/**
 * DTO công khai biểu diễn mục tiêu ứng tuyển đang hoạt động của ứng viên,
 * dùng cho các module khác (assistant, documents, opportunities, practice) kiểm tra điều kiện BR-005
 * mà không phụ thuộc vào tầng domain nội bộ của module career.
 */
public record ActiveCareerTargetView(
        UUID targetId,
        int revision,
        String roleCode,
        String level,
        String japaneseLevel,
        String goal
) {
}
