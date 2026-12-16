package com.ijca.modules.identity.api;

/**
 * Kết quả trả về từ tầng Application kèm ETag phiên bản và cờ phát lại Idempotency.
 */
public record PreferencesResult(
        PreferencesResponse body,
        String etag,
        boolean replayed
) {
}
