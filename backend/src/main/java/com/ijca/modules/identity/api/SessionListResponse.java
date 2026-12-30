package com.ijca.modules.identity.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Phản hồi 200 cho AUX-002 GET /api/v1/sessions.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SessionListResponse(
        List<SessionItemView> items,
        String nextCursor
) {
    public record SessionItemView(
            UUID sessionId,
            String deviceInfo,
            Instant createdAt,
            Instant lastActiveAt,
            Instant absoluteExpiresAt,
            boolean current
    ) {
    }
}
