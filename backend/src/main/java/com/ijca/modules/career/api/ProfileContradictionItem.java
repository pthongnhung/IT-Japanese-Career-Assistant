package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "Cảnh báo thông tin mâu thuẫn hoặc thiếu bằng chứng cần ứng viên lưu ý (FR-PRO-002)")
public record ProfileContradictionItem(
        UUID id,
        String field,
        String code,
        String messageKey
) {
}
