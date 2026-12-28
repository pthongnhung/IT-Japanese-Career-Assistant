package com.ijca.modules.opportunities.application;

import com.ijca.modules.opportunities.api.JdContentPermissionPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Triển khai mặc định fail-closed cho kiểm tra quyền cung cấp/sử dụng nội dung JD (BR-006, BR-018)
 * cho đến khi module quản lý quyền dữ liệu (FR-DATA-001 / data_grant) được triển khai.
 */
@Component
public class DefaultJdContentPermissionPort implements JdContentPermissionPort {

    @Override
    public boolean hasActiveJdContentPermission(UUID ownerId) {
        return false;
    }
}
