package com.ijca.modules.opportunities.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Cổng đọc công khai của module opportunities để module documents (T010, API-019)
 * xác minh chủ sở hữu jdVersionId và lấy tóm tắt JD mà không vi phạm ranh giới Modular Monolith.
 */
public interface JdVersionReadPort {

    Optional<JdVersionReadSnapshot> findJdVersionForOwner(UUID ownerId, UUID jdVersionId);
}
