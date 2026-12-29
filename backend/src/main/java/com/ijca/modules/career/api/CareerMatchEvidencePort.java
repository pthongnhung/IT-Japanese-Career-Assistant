package com.ijca.modules.career.api;

import java.util.Optional;
import java.util.UUID;

/**
 * Cổng đọc công khai của module career để module opportunities (T009, API-026) đọc đúng
 * phiên bản hồ sơ và mục tiêu của cùng chủ sở hữu mà không vi phạm ranh giới Modular Monolith.
 */
public interface CareerMatchEvidencePort {

    Optional<CareerTargetSnapshot> findTargetForOwner(UUID ownerId, UUID targetId);

    Optional<ProfileMatchSnapshot> findProfileVersionForOwner(UUID ownerId, UUID profileVersionId);
}
