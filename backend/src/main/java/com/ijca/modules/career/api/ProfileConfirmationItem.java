package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "Mục hồ sơ cần chủ hồ sơ kiểm tra và xác nhận (BR-007 / BR-031)")
public record ProfileConfirmationItem(
        UUID id,
        String field,
        String key,
        String label,
        String reasonKey
) {
}
