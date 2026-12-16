package com.ijca.shared.health;

import java.time.Instant;

/**
 * Phản hồi kiểm tra kỹ thuật kết nối hệ thống (Backend <-> Database).
 * Đường dẫn /internal/system-check không thuộc hợp đồng nghiệp vụ /api/v1.
 */
public record SystemStatusResponse(
        String application,
        String architecture,
        String status,
        Instant timestampUtc,
        DatabaseStatus database
) {
}
