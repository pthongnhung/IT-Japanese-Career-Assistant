package com.ijca.modules.career.api;

import java.util.UUID;

/**
 * Cổng use case công khai của module career cho API-011 (PUT /api/v1/me/target).
 */
public interface CareerTargetUseCase {

    CareerTargetResult upsertCareerTarget(
            UUID ownerId,
            UpdateCareerTargetRequest request,
            String idempotencyKey,
            String ifMatch,
            String ifNoneMatch
    );
}
