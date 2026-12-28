package com.ijca.modules.opportunities.api;

import java.util.UUID;

/**
 * Cổng ứng dụng công khai cho module opportunities (T007 API-025/API-015 & T008 AUX-013).
 */
public interface JobDescriptionUseCase {

    CreateJobDescriptionResponse submitJobDescription(
            UUID ownerId,
            CreateJobDescriptionRequest request,
            String idempotencyKey
    );

    JobStatusResponse getExtractionJobStatus(UUID ownerId, UUID jobId);

    ApproveJdRequirementsResponse approveJobDescriptionRequirements(
            UUID ownerId,
            UUID jdVersionId,
            ApproveJdRequirementsRequest request,
            String idempotencyKey,
            String ifMatch
    );
}
