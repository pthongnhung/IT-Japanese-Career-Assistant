package com.ijca.modules.documents.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.UUID;

/**
 * Một mẫu CV đã phát hành trả về từ AUX-026 (GET /api/v1/catalog?kind=CV_TEMPLATE&locale=...).
 */
@Schema(description = "Thông tin mẫu CV trong danh mục đã phát hành")
public record CatalogTemplateItemView(
        UUID id,
        String code,
        String name,
        String description,
        boolean supportsVi,
        boolean supportsJa,
        List<String> supportedLanguages,
        String status,
        int version,
        UUID replacementTemplateId
) {
}
