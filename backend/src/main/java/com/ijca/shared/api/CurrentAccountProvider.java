package com.ijca.shared.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Cổng lấy danh tính tài khoản hiện tại từ ngữ cảnh xác thực.
 *
 * Lưu ý phạm vi T004A -> T029:
 * - T004A chưa triển khai JWT/Spring Security (thuộc T029).
 * - Mặc định ở runtime, UnauthenticatedAccountProvider trả về Optional.empty()
 *   để mọi API yêu cầu xác thực luôn trả 401 Unauthorized (không hardcode userId,
 *   không đọc userId tùy ý từ client).
 * - Khi triển khai T029, thay bằng adapter đọc subject UUID từ AccessJWT đã xác thực.
 */
public interface CurrentAccountProvider {

    Optional<UUID> getCurrentAccountId();
}
