package com.ijca.modules.identity.api;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Phản hồi 200 cho API-008 PUT /api/v1/me/grants/{id} và AUX-003 GET /api/v1/me/grants.
 */
public record DataGrantResponse(
        UUID grantId,
        int revision,
        List<UUID> sources,
        String purpose,
        String provider,
        String decision,
        String policyVersion,
        Instant updatedAt
) {
    public record GrantListResponse(
            List<DataGrantResponse> items,
            List<GrantRevisionView> history
    ) {
    }

    public record GrantRevisionView(
            UUID grantId,
            int revision,
            List<UUID> sources,
            String purpose,
            String provider,
            String decision,
            String policyVersion,
            Instant createdAt
    ) {
    }
}
