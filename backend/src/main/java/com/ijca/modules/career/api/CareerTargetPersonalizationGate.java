package com.ijca.modules.career.api;

import java.util.UUID;

/**
 * Cổng kiểm tra điều kiện tiên quyết BR-005 (FR-PRO-001, TC-022) cho các module AI/đánh giá cá nhân hóa.
 *
 * Quy tắc BR-005:
 * - Trước mọi gợi ý hoặc đánh giá cá nhân hóa, phải có đủ 4 trường mục tiêu ứng tuyển hợp lệ
 *   (roleCode, level, japaneseLevel, goal).
 * - Nếu thiếu vị trí hoặc bất kỳ trường bắt buộc nào: ném ApiException HTTP 422 kèm chính xác
 *   danh sách trường cần bổ sung và KHÔNG cho phép gọi nhà cung cấp AI.
 */
public interface CareerTargetPersonalizationGate {

    /**
     * Xác minh chủ sở hữu đang có mục tiêu ứng tuyển active hợp lệ đủ 4 trường trước khi gọi AI.
     */
    ActiveCareerTargetView requireCompleteTargetForPersonalization(UUID ownerId);

    /**
     * Xác minh trực tiếp 4 trường đầu vào mục tiêu ứng tuyển (dùng khi kiểm tra hồ sơ/bản nháp thiếu trường,
     * ví dụ TC-022 thiếu vị trí roleCode -> ném HTTP 422 kèm fields: ["roleCode"] và chặn gọi AI).
     */
    void requireCompleteTargetFields(
            String roleCode,
            String level,
            String japaneseLevel,
            String goal
    );
}
