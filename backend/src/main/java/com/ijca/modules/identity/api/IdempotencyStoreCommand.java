package com.ijca.modules.identity.api;

import java.time.Instant;
import java.util.UUID;

/**
 * Dữ liệu ghi bản ghi chống trùng (Idempotency-Key) trong cùng transaction nghiệp vụ.
 */
public record IdempotencyStoreCommand(
        UUID ownerId,
        String operation,
        String idempotencyKey,
        String requestHash,
        int responseStatus,
        String responseEtag,
        String responseBodyJson,
        Instant createdAt
) {
}
