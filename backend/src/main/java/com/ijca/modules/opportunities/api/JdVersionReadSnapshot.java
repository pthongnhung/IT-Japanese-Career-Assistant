package com.ijca.modules.opportunities.api;

import java.util.List;
import java.util.UUID;

/**
 * Ảnh chụp chỉ-đọc của một phiên bản JD thuộc chủ sở hữu phục vụ tạo CV gắn JD (T010, FR-CV-003).
 */
public record JdVersionReadSnapshot(
        UUID id,
        UUID rootId,
        int rev,
        boolean approved,
        String taskLang,
        String feedbackLang,
        String sourceUrl,
        List<String> requirementSummaries
) {
}
