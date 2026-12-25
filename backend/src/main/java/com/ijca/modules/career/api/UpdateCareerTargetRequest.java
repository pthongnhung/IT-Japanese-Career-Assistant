package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO yêu cầu lưu/cập nhật mục tiêu ứng tuyển (PUT /api/v1/me/target - API-011).
 * Bắt buộc sử dụng chính xác 4 tên trường theo hợp đồng OpenAPI: roleCode, level, japaneseLevel, goal.
 */
@Schema(description = "Yêu cầu xác định mục tiêu ứng tuyển gồm 4 trường bắt buộc (FR-PRO-001)")
public record UpdateCareerTargetRequest(
        @Schema(description = "Mã vị trí ứng tuyển đang hoạt động trong danh mục (ví dụ BACKEND, FRONTEND, BRSE)", example = "BACKEND", requiredMode = Schema.RequiredMode.REQUIRED)
        String roleCode,

        @Schema(description = "Cấp độ mục tiêu", example = "INTERN", allowableValues = {"INTERN", "FRESHER", "JUNIOR", "MIDDLE", "SENIOR"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String level,

        @Schema(description = "Trình độ tiếng Nhật tự khai (không suy diễn chứng chỉ JLPT)", example = "N4", allowableValues = {"NONE", "N5", "N4", "N3", "N2", "N1"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String japaneseLevel,

        @Schema(description = "Mục tiêu nghề nghiệp (5-500 ký tự, hỗ trợ tiếng Việt và tiếng Nhật)", example = "Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.", minLength = 5, maxLength = 500, requiredMode = Schema.RequiredMode.REQUIRED)
        String goal
) {
}
