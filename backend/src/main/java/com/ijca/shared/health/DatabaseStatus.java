package com.ijca.shared.health;

/**
 * Thông tin trạng thái kết nối cơ sở dữ liệu phục vụ kiểm tra kỹ thuật T001.
 */
public record DatabaseStatus(
        boolean connected,
        String product,
        String version,
        String databaseName,
        long latencyMs,
        String message
) {
}
