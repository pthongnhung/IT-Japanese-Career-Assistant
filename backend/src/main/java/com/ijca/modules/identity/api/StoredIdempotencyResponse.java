package com.ijca.modules.identity.api;

/**
 * Phản hồi đã lưu từ bảng idempotency_record khi phát lại (replay) trong khung 24 giờ.
 */
public record StoredIdempotencyResponse(
        int status,
        String etag,
        String responseBodyJson
) {
}
