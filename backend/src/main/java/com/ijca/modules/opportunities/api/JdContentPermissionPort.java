package com.ijca.modules.opportunities.api;

import java.util.UUID;

/**
 * Cổng kiểm tra quyền xác nhận cung cấp/sử dụng nội dung JD phía máy chủ (BR-006, BR-018, FR-JD-001).
 * Trước khi có module phân quyền dữ liệu (FR-DATA-001 / data_grant), triển khai mặc định fail-closed (false -> 403).
 */
public interface JdContentPermissionPort {

    boolean hasActiveJdContentPermission(UUID ownerId);
}
