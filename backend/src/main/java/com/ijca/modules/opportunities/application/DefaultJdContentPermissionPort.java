package com.ijca.modules.opportunities.application;

import com.ijca.modules.identity.api.DataGrantQueryPort;
import com.ijca.modules.opportunities.api.JdContentPermissionPort;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Bộ chuyển đổi kiểm tra quyền cung cấp/sử dụng nội dung JD (BR-006, BR-018, FR-DATA-001)
 * thông qua cổng công khai DataGrantQueryPort của module identity.
 * Fail-closed: luôn trả về false khi chưa có bản ghi GRANT còn hiệu lực cho mục đích JD_ANALYSIS.
 */
@Component
public class DefaultJdContentPermissionPort implements JdContentPermissionPort {

    public static final String PURPOSE_JD_ANALYSIS = "JD_ANALYSIS";

    private final DataGrantQueryPort dataGrantQueryPort;

    public DefaultJdContentPermissionPort(DataGrantQueryPort dataGrantQueryPort) {
        this.dataGrantQueryPort = dataGrantQueryPort;
    }

    @Override
    public boolean hasActiveJdContentPermission(UUID ownerId) {
        return dataGrantQueryPort.hasActiveGrantForPurpose(ownerId, PURPOSE_JD_ANALYSIS);
    }
}
