package com.ijca.modules.career.api;

/**
 * Kết quả trả về từ tầng Application Service cho API-011 kèm ETag và cờ phát lại Idempotency.
 */
public record CareerTargetResult(
        CareerTargetResponse body,
        String etag,
        boolean replayed
) {
}
