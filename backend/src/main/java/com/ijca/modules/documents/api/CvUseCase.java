package com.ijca.modules.documents.api;

import java.util.UUID;

/**
 * Cổng Use Case công khai của module documents cho T010 (FR-CV-003, UC-008, API-019, AUX-009, AUX-026).
 */
public interface CvUseCase {

    CreateCvResponse createCv(UUID ownerId, CreateCvRequest request, String idempotencyKey);

    CvListResponse listCvs(UUID ownerId, String cursor, String query);

    CatalogResponse getCatalog(UUID ownerId, String kind, String locale);
}
