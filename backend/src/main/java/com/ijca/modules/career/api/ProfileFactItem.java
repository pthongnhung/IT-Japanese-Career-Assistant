package com.ijca.modules.career.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "Dữ kiện hồ sơ chuẩn hóa tương thích schema OpenAPI Fact")
public record ProfileFactItem(
        UUID id,
        String field,
        String factKey,
        String value,
        String sourceType,
        String locator,
        boolean confirmed
) {
}
