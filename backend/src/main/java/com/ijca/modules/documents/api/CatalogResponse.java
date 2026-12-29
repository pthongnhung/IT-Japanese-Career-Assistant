package com.ijca.modules.documents.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Phản hồi 200 OK của AUX-026 (GET /api/v1/catalog).
 */
@Schema(description = "Kết quả danh mục mẫu CV đã phát hành theo ngôn ngữ hiển thị")
public record CatalogResponse(
        String kind,
        String locale,
        List<CatalogTemplateItemView> items
) {
}
