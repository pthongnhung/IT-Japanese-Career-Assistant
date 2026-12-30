package com.ijca.modules.identity.api;

import java.util.UUID;

/**
 * Cổng công khai của module identity cung cấp truy vấn quyền dùng dữ liệu AI (FR-DATA-001).
 * Mọi module nghiệp vụ (opportunities, documents, assistant...) chỉ kiểm tra quyền qua cổng này.
 * Fail-closed: mặc định luôn false nếu không tồn tại bản ghi quyết định GRANT còn hiệu lực.
 */
public interface DataGrantQueryPort {

    boolean hasActiveGrantForPurpose(UUID ownerId, String purpose);

    boolean hasActiveGrantForSource(UUID ownerId, UUID sourceId, String purpose);

    /**
     * Kiểm tra lại ngay trước khi xuất bản kết quả xử lý (BR-018 / TC-136):
     * nếu quyền đã bị rút (REVOKE hoặc đã xóa) thì từ chối xuất bản kết quả muộn.
     */
    boolean canPublishResult(UUID ownerId, UUID grantId, int minRevision);
}
