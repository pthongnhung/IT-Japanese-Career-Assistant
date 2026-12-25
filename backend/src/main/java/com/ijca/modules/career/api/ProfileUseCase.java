package com.ijca.modules.career.api;

import java.util.UUID;

/**
 * Cổng use case công khai của module career cho FR-PRO-002 (AUX-006 & API-012).
 */
public interface ProfileUseCase {

    ProfileReadResult getCurrentProfile(UUID ownerId);

    ProfileUpdateResult upsertProfile(
            UUID ownerId,
            UpdateProfileRequest request,
            String idempotencyKey,
            String ifMatch,
            String ifNoneMatch
    );
}
