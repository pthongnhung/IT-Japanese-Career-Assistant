package com.ijca.modules.identity.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdempotencyStoreCommand;
import com.ijca.modules.identity.api.PreferenceUseCase;
import com.ijca.modules.identity.api.PreferencesResponse;
import com.ijca.modules.identity.api.PreferencesResult;
import com.ijca.modules.identity.api.StoredIdempotencyResponse;
import com.ijca.modules.identity.api.UpdatePreferencesRequest;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.domain.Preference;
import com.ijca.modules.identity.domain.PreferenceValidationRules;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.PreferenceRepository;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import com.ijca.shared.api.VersionPrecondition;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application Service cho FR-LANG-001 (API-010 & AUX-005).
 *
 * Quy tắc nghiệp vụ được thực thi:
 * - BR-009: 3 lựa chọn ngôn ngữ (uiLang, taskLang, feedbackLang) độc lập tuyệt đối, không tự đồng bộ.
 * - BR-015 & I18N-03: zone bắt buộc là múi giờ IANA hợp lệ, độc lập với ngôn ngữ giao diện.
 * - BR-030: Kiểm tra phiên bản bằng If-Match (ETag) hoặc If-None-Match: *; xung đột trả HTTP 412.
 * - SRS Ch. 16: Idempotency-Key 16–128 ký tự, ràng buộc theo (user_id, operation, key) và SHA-256 payload trong 24 giờ.
 */
@Service
public class PreferenceService implements PreferenceUseCase {

    static final String OPERATION_PUT_PREFERENCES = "PUT /api/v1/me/preferences";

    private final AccountRepository accountRepository;
    private final PreferenceRepository preferenceRepository;
    private final IdempotencyPort idempotencyPort;
    private final ObjectMapper objectMapper;

    public PreferenceService(
            AccountRepository accountRepository,
            PreferenceRepository preferenceRepository,
            IdempotencyPort idempotencyPort,
            ObjectMapper objectMapper
    ) {
        this.accountRepository = accountRepository;
        this.preferenceRepository = preferenceRepository;
        this.idempotencyPort = idempotencyPort;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public PreferencesResult getPreferences(UUID ownerId) {
        requireVerifiedActiveAccount(ownerId);

        Preference preference = preferenceRepository.findByUserId(ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "PREFERENCES_NOT_FOUND",
                        "preferences.not_found",
                        List.of(),
                        false
                ));

        return new PreferencesResult(toResponse(preference), preference.toEtag(), false);
    }

    @Override
    @Transactional
    public PreferencesResult updatePreferences(
            UUID ownerId,
            UpdatePreferencesRequest request,
            String idempotencyKey,
            String ifMatch,
            String ifNoneMatch
    ) {
        requireVerifiedActiveAccount(ownerId);

        String normalizedKey = IdempotencyHeaderSupport.requireValidKey(idempotencyKey);
        validatePayload(request);
        VersionPrecondition precondition = VersionPrecondition.parse(
                ifMatch,
                ifNoneMatch,
                "preferences.precondition.required",
                "preferences.version.mismatch"
        );

        Instant now = Instant.now();
        String requestHash = IdempotencyHeaderSupport.sha256Canonical(
                request.uiLang(),
                request.taskLang(),
                request.feedbackLang(),
                request.zone()
        );

        Optional<StoredIdempotencyResponse> replayedOpt = idempotencyPort.findReplayOrRejectConflict(
                ownerId,
                OPERATION_PUT_PREFERENCES,
                normalizedKey,
                requestHash,
                now
        );
        if (replayedOpt.isPresent()) {
            StoredIdempotencyResponse stored = replayedOpt.get();
            PreferencesResponse cachedResponse = deserializeResponse(stored.responseBodyJson());
            return new PreferencesResult(cachedResponse, stored.etag(), true);
        }

        PreferencesResult result;
        if (precondition.createOnly()) {
            result = createFirstPreferences(ownerId, request, now);
        } else {
            result = updateExistingPreferences(ownerId, request, precondition.expectedRev(), now);
        }

        idempotencyPort.storeRecord(new IdempotencyStoreCommand(
                ownerId,
                OPERATION_PUT_PREFERENCES,
                normalizedKey,
                requestHash,
                HttpStatus.OK.value(),
                result.etag(),
                serializeResponse(result.body()),
                now
        ));
        return result;
    }

    private PreferencesResult createFirstPreferences(
            UUID ownerId,
            UpdatePreferencesRequest request,
            Instant now
    ) {
        if (preferenceRepository.findByUserId(ownerId).isPresent()) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "preferences.already_exists",
                    List.of("If-None-Match"),
                    false
            );
        }

        Preference created = new Preference(
                UUID.randomUUID(),
                ownerId,
                request.uiLang(),
                request.taskLang(),
                request.feedbackLang(),
                request.zone(),
                1,
                now
        );

        try {
            preferenceRepository.saveAndFlush(created);
        } catch (DataIntegrityViolationException ex) {
            // Hai yêu cầu tạo đồng thời cùng If-None-Match: *
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "preferences.already_exists",
                    List.of("If-None-Match"),
                    false
            );
        }

        return new PreferencesResult(toResponse(created), created.toEtag(), false);
    }

    private PreferencesResult updateExistingPreferences(
            UUID ownerId,
            UpdatePreferencesRequest request,
            int expectedRev,
            Instant now
    ) {
        int updatedRows = preferenceRepository.updateIfRevisionMatches(
                ownerId,
                expectedRev,
                request.uiLang(),
                request.taskLang(),
                request.feedbackLang(),
                request.zone(),
                now
        );

        if (updatedRows == 0) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "preferences.version.mismatch",
                    List.of("If-Match"),
                    false
            );
        }

        int nextRev = expectedRev + 1;
        PreferencesResponse body = new PreferencesResponse(
                request.uiLang(),
                request.taskLang(),
                request.feedbackLang(),
                request.zone()
        );
        return new PreferencesResult(body, VersionPrecondition.formatEtag(nextRev), false);
    }

    private void requireVerifiedActiveAccount(UUID ownerId) {
        if (ownerId == null) {
            throw new ApiException(
                    HttpStatus.UNAUTHORIZED,
                    "UNAUTHORIZED",
                    "auth.required",
                    List.of(),
                    false
            );
        }

        Account account = accountRepository.findById(ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "ACCOUNT_FORBIDDEN",
                        "account.not_verified_or_inactive",
                        List.of(),
                        false
                ));

        if (account.getStatus() != AccountStatus.ACTIVE || account.getVerifiedAt() == null) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ACCOUNT_FORBIDDEN",
                    "account.not_verified_or_inactive",
                    List.of(),
                    false
            );
        }
    }

    private void validatePayload(UpdatePreferencesRequest request) {
        if (request == null) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "preferences.validation.failed",
                    List.of("uiLang", "taskLang", "feedbackLang", "zone"),
                    false
            );
        }

        List<String> invalidFields = PreferenceValidationRules.findInvalidFields(
                request.uiLang(),
                request.taskLang(),
                request.feedbackLang(),
                request.zone()
        );

        if (!invalidFields.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "preferences.validation.failed",
                    invalidFields,
                    false
            );
        }
    }

    private String serializeResponse(PreferencesResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize PreferencesResponse", ex);
        }
    }

    private PreferencesResponse deserializeResponse(String json) {
        try {
            return objectMapper.readValue(json, PreferencesResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize cached PreferencesResponse", ex);
        }
    }

    private PreferencesResponse toResponse(Preference preference) {
        return new PreferencesResponse(
                preference.getUiLang(),
                preference.getTaskLang(),
                preference.getFeedbackLang(),
                preference.getZone()
        );
    }
}
