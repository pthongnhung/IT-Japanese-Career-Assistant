package com.ijca.modules.opportunities.api;

import java.util.UUID;

public interface JobDescriptionUseCase {

    CreateJobDescriptionResponse submitJobDescription(
            UUID ownerId,
            CreateJobDescriptionRequest request,
            String idempotencyKey
    );

    JobStatusResponse getExtractionJobStatus(UUID ownerId, UUID jobId);
}
