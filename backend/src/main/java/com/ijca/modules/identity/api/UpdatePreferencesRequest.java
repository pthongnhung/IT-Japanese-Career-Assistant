package com.ijca.modules.identity.api;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO yêu cầu cập nhật bộ 4 tùy chọn ngôn ngữ và múi giờ độc lập (PUT /api/v1/me/preferences).
 * Cả 4 trường đều bắt buộc và độc lập theo BR-009, BR-015.
 */
@Schema(description = "Yêu cầu cập nhật 4 tùy chọn ngôn ngữ và múi giờ độc lập")
public record UpdatePreferencesRequest(
        @Schema(description = "Ngôn ngữ giao diện (vi hoặc ja)", example = "vi", allowableValues = {"vi", "ja"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String uiLang,

        @Schema(description = "Ngôn ngữ tác vụ (vi hoặc ja)", example = "ja", allowableValues = {"vi", "ja"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String taskLang,

        @Schema(description = "Ngôn ngữ phản hồi (vi hoặc ja)", example = "vi", allowableValues = {"vi", "ja"}, requiredMode = Schema.RequiredMode.REQUIRED)
        String feedbackLang,

        @Schema(description = "Múi giờ IANA hợp lệ (ví dụ Asia/Ho_Chi_Minh, Asia/Tokyo)", example = "Asia/Ho_Chi_Minh", requiredMode = Schema.RequiredMode.REQUIRED)
        String zone
) {
}
