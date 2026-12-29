package com.ijca.modules.documents.api;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * Phản hồi 200 OK của AUX-009 (GET /api/v1/cvs).
 */
@Schema(description = "Danh sách CV của chính chủ theo trang cursor")
public record CvListResponse(
        @Schema(description = "Danh sách CV sắp theo updatedAt giảm dần", requiredMode = Schema.RequiredMode.REQUIRED)
        List<CvListItemView> items,
        @Schema(description = "Con trỏ trang kế tiếp (null nếu đã hết)")
        String nextCursor
) {
}
