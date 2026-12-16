package com.ijca.modules.identity.api;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * DTO phản hồi bộ 4 tùy chọn ngôn ngữ và múi giờ độc lập (API-010, AUX-005).
 */
@Schema(description = "Bộ 4 tùy chọn ngôn ngữ giao diện, tác vụ, phản hồi và múi giờ IANA độc lập")
public record PreferencesResponse(
        @Schema(description = "Ngôn ngữ giao diện (vi hoặc ja)", example = "vi", allowableValues = {"vi", "ja"})
        String uiLang,

        @Schema(description = "Ngôn ngữ tác vụ làm việc (vi hoặc ja)", example = "ja", allowableValues = {"vi", "ja"})
        String taskLang,

        @Schema(description = "Ngôn ngữ nhận xét/phản hồi (vi hoặc ja)", example = "vi", allowableValues = {"vi", "ja"})
        String feedbackLang,

        @Schema(description = "Múi giờ IANA hợp lệ (BR-015)", example = "Asia/Ho_Chi_Minh")
        String zone
) {
}
