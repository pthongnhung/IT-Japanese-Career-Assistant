package com.ijca.modules.identity.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.identity.api.DataGrantQueryPort;
import com.ijca.modules.identity.api.DataGrantResponse;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdempotencyStoreCommand;
import com.ijca.modules.identity.api.StoredIdempotencyResponse;
import com.ijca.modules.identity.api.UpsertDataGrantRequest;
import com.ijca.modules.identity.domain.AuthValidationRules;
import com.ijca.modules.identity.domain.DataGrant;
import com.ijca.modules.identity.domain.DataGrantDecision;
import com.ijca.modules.identity.domain.DataGrantRevision;
import com.ijca.modules.identity.infrastructure.DataGrantRepository;
import com.ijca.modules.identity.infrastructure.DataGrantRevisionRepository;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dịch vụ cấp, xem lịch sử và rút quyền dùng dữ liệu AI (FR-DATA-001; API-008, AUX-003, AUX-030).
 * Thực thi fail-closed (BR-006, BR-018) và cô lập quyền sở hữu 404 (BR-004).
 */
@Service
public class DataGrantService implements DataGrantQueryPort {

    private static final String OP_UPSERT_PREFIX = "API-008:PUT:/api/v1/me/grants/";
    private static final String OP_DELETE_PREFIX = "AUX-030:DELETE:/api/v1/me/grants/";
    private static final TypeReference<List<UUID>> UUID_LIST_TYPE = new TypeReference<>() {
    };

    private final DataGrantRepository dataGrantRepository;
    private final DataGrantRevisionRepository dataGrantRevisionRepository;
    private final IdempotencyPort idempotencyPort;
    private final ObjectMapper objectMapper;

    public DataGrantService(
            DataGrantRepository dataGrantRepository,
            DataGrantRevisionRepository dataGrantRevisionRepository,
            IdempotencyPort idempotencyPort,
            ObjectMapper objectMapper
    ) {
        this.dataGrantRepository = dataGrantRepository;
        this.dataGrantRevisionRepository = dataGrantRevisionRepository;
        this.idempotencyPort = idempotencyPort;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public DataGrantResponse upsertGrant(
            UUID ownerId,
            UUID grantId,
            UpsertDataGrantRequest request,
            String rawIdempotencyKey
    ) {
        if (request == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST_BODY", "request.body.malformed", List.of(), false);
        }
        AuthValidationRules.rejectUnknownFields(request.getUnknownFields());
        String idempotencyKey = IdempotencyHeaderSupport.requireValidKey(rawIdempotencyKey);

        List<UUID> sources = AuthValidationRules.requireValidGrantSources(request.getSources());
        String purpose = AuthValidationRules.requireNonBlankField(
                request.getPurpose(), "purpose", 120, "grant.validation.purpose_required");
        String provider = AuthValidationRules.requireNonBlankField(
                request.getProvider(), "provider", 120, "grant.validation.provider_required");
        DataGrantDecision decision = AuthValidationRules.requireValidDecision(request.getDecision());
        String policyVersion = AuthValidationRules.requireNonBlankField(
                request.getPolicyVersion(), "policyVersion", 64, "grant.validation.policy_version_required");

        Instant now = Instant.now();
        String sourcesJson = serializeJson(sources);
        String operation = OP_UPSERT_PREFIX + grantId;
        String requestHash = IdempotencyHeaderSupport.sha256Canonical(
                ownerId.toString(), grantId.toString(), sourcesJson, purpose, provider, decision.name(), policyVersion);

        Optional<StoredIdempotencyResponse> replay = idempotencyPort.findReplayOrRejectConflict(
                ownerId, operation, idempotencyKey, requestHash, now);
        if (replay.isPresent()) {
            return deserializeGrantResponse(replay.get().responseBodyJson());
        }

        Optional<DataGrant> existingOpt = dataGrantRepository.findById(grantId);
        DataGrant grant;
        if (existingOpt.isPresent()) {
            DataGrant existing = existingOpt.get();
            if (!existing.getUserId().equals(ownerId)) {
                // BR-004: không tiết lộ grantId thuộc chủ tài khoản khác
                throw new ApiException(
                        HttpStatus.NOT_FOUND,
                        "GRANT_NOT_FOUND",
                        "grant.not_found",
                        List.of("id"),
                        false
                );
            }
            existing.updateGrant(sourcesJson, purpose, provider, decision, policyVersion, now);
            grant = dataGrantRepository.saveAndFlush(existing);
        } else {
            grant = dataGrantRepository.saveAndFlush(new DataGrant(
                    grantId,
                    ownerId,
                    sourcesJson,
                    purpose,
                    provider,
                    decision,
                    policyVersion,
                    1,
                    now
            ));
        }

        dataGrantRevisionRepository.saveAndFlush(new DataGrantRevision(
                UUID.randomUUID(),
                grant.getId(),
                ownerId,
                grant.getRevision(),
                grant.getSourcesJson(),
                grant.getPurpose(),
                grant.getProvider(),
                grant.getDecision(),
                grant.getPolicyVersion(),
                now
        ));

        DataGrantResponse response = toResponse(grant);
        idempotencyPort.storeRecord(new IdempotencyStoreCommand(
                ownerId,
                operation,
                idempotencyKey,
                requestHash,
                200,
                null,
                serializeJson(response),
                now
        ));
        return response;
    }

    @Transactional(readOnly = true)
    public DataGrantResponse.GrantListResponse listGrants(UUID ownerId) {
        List<DataGrantResponse> items = dataGrantRepository.findByUserIdOrderByUpdatedAtDesc(ownerId)
                .stream()
                .map(this::toResponse)
                .toList();
        List<DataGrantResponse.GrantRevisionView> history = dataGrantRevisionRepository
                .findByUserIdOrderByCreatedAtDesc(ownerId)
                .stream()
                .map(rev -> new DataGrantResponse.GrantRevisionView(
                        rev.getGrantId(),
                        rev.getRevision(),
                        deserializeSources(rev.getSourcesJson()),
                        rev.getPurpose(),
                        rev.getProvider(),
                        rev.getDecision().name(),
                        rev.getPolicyVersion(),
                        rev.getCreatedAt()
                ))
                .toList();
        return new DataGrantResponse.GrantListResponse(items, history);
    }

    @Transactional
    public void revokeAllInGrant(UUID ownerId, UUID grantId, String rawIdempotencyKey) {
        String idempotencyKey = IdempotencyHeaderSupport.requireValidKey(rawIdempotencyKey);
        Instant now = Instant.now();
        String operation = OP_DELETE_PREFIX + grantId;
        String requestHash = IdempotencyHeaderSupport.sha256Canonical(ownerId.toString(), grantId.toString());

        Optional<StoredIdempotencyResponse> replay = idempotencyPort.findReplayOrRejectConflict(
                ownerId, operation, idempotencyKey, requestHash, now);
        if (replay.isPresent()) {
            return;
        }

        DataGrant grant = dataGrantRepository.findByIdAndUserId(grantId, ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "GRANT_NOT_FOUND",
                        "grant.not_found",
                        List.of("id"),
                        false
                ));

        grant.revokeImmediately(now);
        dataGrantRepository.saveAndFlush(grant);

        dataGrantRevisionRepository.saveAndFlush(new DataGrantRevision(
                UUID.randomUUID(),
                grant.getId(),
                ownerId,
                grant.getRevision(),
                grant.getSourcesJson(),
                grant.getPurpose(),
                grant.getProvider(),
                DataGrantDecision.REVOKE,
                grant.getPolicyVersion(),
                now
        ));

        idempotencyPort.storeRecord(new IdempotencyStoreCommand(
                ownerId,
                operation,
                idempotencyKey,
                requestHash,
                204,
                null,
                "{}",
                now
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasActiveGrantForPurpose(UUID ownerId, String purpose) {
        if (ownerId == null || purpose == null || purpose.isBlank()) {
            return false;
        }
        return !dataGrantRepository
                .findByUserIdAndPurposeAndDecision(ownerId, purpose.trim(), DataGrantDecision.GRANT)
                .isEmpty();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasActiveGrantForSource(UUID ownerId, UUID sourceId, String purpose) {
        if (ownerId == null || sourceId == null || purpose == null || purpose.isBlank()) {
            return false;
        }
        List<DataGrant> activeGrants = dataGrantRepository
                .findByUserIdAndPurposeAndDecision(ownerId, purpose.trim(), DataGrantDecision.GRANT);
        for (DataGrant grant : activeGrants) {
            if (deserializeSources(grant.getSourcesJson()).contains(sourceId)) {
                return true;
            }
        }
        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean canPublishResult(UUID ownerId, UUID grantId, int minRevision) {
        if (ownerId == null || grantId == null) {
            return false;
        }
        return dataGrantRepository.findByIdAndUserId(grantId, ownerId)
                .map(grant -> grant.isGranted() && grant.getRevision() >= minRevision)
                .orElse(false);
    }

    private DataGrantResponse toResponse(DataGrant grant) {
        return new DataGrantResponse(
                grant.getId(),
                grant.getRevision(),
                deserializeSources(grant.getSourcesJson()),
                grant.getPurpose(),
                grant.getProvider(),
                grant.getDecision().name(),
                grant.getPolicyVersion(),
                grant.getUpdatedAt()
        );
    }

    private String serializeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize JSON", ex);
        }
    }

    private List<UUID> deserializeSources(String json) {
        try {
            return objectMapper.readValue(json, UUID_LIST_TYPE);
        } catch (JsonProcessingException ex) {
            return List.of();
        }
    }

    private DataGrantResponse deserializeGrantResponse(String json) {
        try {
            return objectMapper.readValue(json, DataGrantResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize grant response", ex);
        }
    }
}
