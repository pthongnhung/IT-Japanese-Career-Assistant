package com.ijca.shared.security;

import java.util.UUID;

/**
 * Thông tin định danh chủ tài khoản đã được xác thực từ AccessJWT (sub, sid, role).
 */
public record AuthenticatedAccountPrincipal(
        UUID accountId,
        UUID sessionId,
        String role
) {
}
