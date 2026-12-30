package com.ijca.modules.identity.api;

import java.util.UUID;

/**
 * Cổng công khai của module identity cho phép lớp bảo mật dùng chung xác minh
 * phiên (sid trong AccessJWT) còn hoạt động, chưa bị thu hồi và chưa hết hạn tuyệt đối.
 */
public interface AuthSessionValidationPort {

    boolean isSessionActive(UUID accountId, UUID sessionId);
}
