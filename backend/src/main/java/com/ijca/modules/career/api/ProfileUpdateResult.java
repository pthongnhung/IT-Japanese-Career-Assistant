package com.ijca.modules.career.api;

public record ProfileUpdateResult(
        ProfileUpdateResponse body,
        String etag,
        boolean replayed
) {
}
