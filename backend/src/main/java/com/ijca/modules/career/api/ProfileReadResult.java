package com.ijca.modules.career.api;

public record ProfileReadResult(
        ProfileStateResponse body,
        String etag
) {
}
