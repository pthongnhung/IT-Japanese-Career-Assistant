package com.ijca.modules.identity.api;

import java.util.UUID;

/**
 * Phản hồi 200 cho API-003 (đăng nhập) và API-004 (gia hạn phiên).
 */
public record SessionTokenResponse(
        String accessToken,
        long expiresIn,
        UUID sessionId,
        String csrfToken,
        String role
) {
}
