package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

/**
 * Phản hồi HTTP 200 của API-012 (PUT /api/v1/me/profile).
 * Có bắt buộc profileVersionId theo OpenAPI và danh sách mục cần xác nhận / cảnh báo mâu thuẫn.
 */
@Schema(description = "Kết quả lưu phiên bản hồ sơ mới (API-012)")
public record ProfileUpdateResponse(
        @Schema(description = "UUID phiên bản hồ sơ mới tạo", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID profileVersionId,

        @Schema(description = "Số phiên bản hồ sơ tăng dần từ 1", example = "1", requiredMode = Schema.RequiredMode.REQUIRED)
        int revision,

        @Schema(description = "UUID phiên bản cha ngay trước đó (null nếu là bản đầu tiên)")
        UUID parentId,

        @Schema(description = "UUID mục tiêu ứng tuyển hiện hành được gắn vào phiên bản hồ sơ (có thể null nếu bỏ qua T005)")
        UUID targetId,

        @Schema(description = "Danh sách mục chưa xác nhận cần chủ hồ sơ xem lại")
        List<ProfileConfirmationItem> itemsNeedingConfirmation,

        @Schema(description = "Danh sách cảnh báo mâu thuẫn dữ kiện")
        List<ProfileContradictionItem> contradictions,

        @Schema(description = "Tổng số dự án trong phiên bản hồ sơ này")
        int projectCount,

        @Schema(description = "Tổng số mục kinh nghiệm làm việc chính thức trong phiên bản hồ sơ này")
        int workExperienceCount,

        @Schema(description = "Tổng số chứng chỉ ở trạng thái ACHIEVED và đã xác nhận")
        int achievedCertificationCount
) {
}
