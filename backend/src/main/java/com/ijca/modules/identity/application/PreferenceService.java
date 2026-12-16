package com.ijca.modules.identity.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.identity.api.PreferenceUseCase;
import com.ijca.modules.identity.api.PreferencesResponse;
import com.ijca.modules.identity.api.PreferencesResult;
import com.ijca.modules.identity.api.UpdatePreferencesRequest;
import com.ijca.modules.identity.domain.Account;
import com.ijca.modules.identity.domain.AccountStatus;
import com.ijca.modules.identity.domain.IdempotencyRecord;
import com.ijca.modules.identity.domain.Preference;
import com.ijca.modules.identity.domain.PreferenceValidationRules;
import com.ijca.modules.identity.infrastructure.AccountRepository;
import com.ijca.modules.identity.infrastructure.IdempotencyRecordRepository;
import com.ijca.modules.identity.infrastructure.PreferenceRepository;
import com.ijca.shared.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
    private static final Duration IDEMPOTENCY_TTL = Duration.ofHours(24);
    private static final int IDEMPOTENCY_KEY_MIN = 16;
    private static final int IDEMPOTENCY_KEY_MAX = 128;
    private static final Pattern STRONG_ETAG_PATTERN = Pattern.compile("^\"v([1-9][0-9]*)\"$");

    private final AccountRepository accountRepository;
    private final PreferenceRepository preferenceRepository;
    private final IdempotencyRecordRepository idempotencyRecordRepository;
    private final ObjectMapper objectMapper;

    public PreferenceService(
            AccountRepository accountRepository,
            PreferenceRepository preferenceRepository,
            IdempotencyRecordRepository idempotencyRecordRepository,
            ObjectMapper objectMapper
    ) {
        this.accountRepository = accountRepository;
        this.preferenceRepository = preferenceRepository;
        this.idempotencyRecordRepository = idempotencyRecordRepository;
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

        String normalizedKey = validateIdempotencyKey(idempotencyKey);
        validatePayload(request);
        Precondition precondition = parsePrecondition(ifMatch, ifNoneMatch);

        Instant now = Instant.now();
        String requestHash = sha256Payload(request);

        Optional<IdempotencyRecord> existingRecordOpt = idempotencyRecordRepository
                .findByUserIdAndOperationAndIdempotencyKey(ownerId, OPERATION_PUT_PREFERENCES, normalizedKey);

        if (existingRecordOpt.isPresent()) {
            IdempotencyRecord existingRecord = existingRecordOpt.get();
            if (!existingRecord.isExpiredAt(now)) {
                if (!existingRecord.getRequestHash().equals(requestHash)) {
                    throw new ApiException(
                            HttpStatus.CONFLICT,
                            "IDEMPOTENCY_CONFLICT",
                            "idempotency.key.reused_with_different_payload",
                            List.of("Idempotency-Key"),
                            false
                    );
                }
                PreferencesResponse cachedResponse = deserializeResponse(existingRecord.getResponseBody());
                return new PreferencesResult(cachedResponse, existingRecord.getResponseEtag(), true);
            }
            // Bản ghi đã quá hạn 24 giờ -> dọn trước khi ghi bản mới
            idempotencyRecordRepository.delete(existingRecord);
            idempotencyRecordRepository.flush();
        }

        PreferencesResult result;
        if (precondition.createOnly()) {
            result = createFirstPreferences(ownerId, request, now);
        } else {
            result = updateExistingPreferences(ownerId, request, precondition.expectedRev(), now);
        }

        persistIdempotencyRecord(ownerId, normalizedKey, requestHash, result, now);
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
        return new PreferencesResult(body, "\"v" + nextRev + "\"", false);
    }

    private void persistIdempotencyRecord(
            UUID ownerId,
            String idempotencyKey,
            String requestHash,
            PreferencesResult result,
            Instant now
    ) {
        IdempotencyRecord record = new IdempotencyRecord(
                UUID.randomUUID(),
                ownerId,
                OPERATION_PUT_PREFERENCES,
                idempotencyKey,
                requestHash,
                HttpStatus.OK.value(),
                result.etag(),
                serializeResponse(result.body()),
                now,
                now.plus(IDEMPOTENCY_TTL)
        );
        try {
            idempotencyRecordRepository.saveAndFlush(record);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "IDEMPOTENCY_CONFLICT",
                    "idempotency.key.concurrent_conflict",
                    List.of("Idempotency-Key"),
                    true
            );
        }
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

    private String validateIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_IDEMPOTENCY_KEY",
                    "idempotency.key.required",
                    List.of("Idempotency-Key"),
                    false
            );
        }
        String trimmed = idempotencyKey.trim();
        if (trimmed.length() < IDEMPOTENCY_KEY_MIN || trimmed.length() > IDEMPOTENCY_KEY_MAX) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_IDEMPOTENCY_KEY",
                    "idempotency.key.invalid_length",
                    List.of("Idempotency-Key"),
                    false
            );
        }
        return trimmed;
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

    private Precondition parsePrecondition(String ifMatch, String ifNoneMatch) {
        boolean hasIfMatch = ifMatch != null && !ifMatch.isBlank();
        boolean hasIfNoneMatch = ifNoneMatch != null && !ifNoneMatch.isBlank();

        if (hasIfMatch && hasIfNoneMatch) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_PRECONDITION_HEADERS",
                    "precondition.mutually_exclusive",
                    List.of("If-Match", "If-None-Match"),
                    false
            );
        }

        if (!hasIfMatch && !hasIfNoneMatch) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "PRECONDITION_REQUIRED",
                    "preferences.precondition.required",
                    List.of("If-Match"),
                    false
            );
        }

        if (hasIfNoneMatch) {
            if (!"*".equals(ifNoneMatch.trim())) {
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_IF_NONE_MATCH",
                        "precondition.if_none_match.wildcard_only",
                        List.of("If-None-Match"),
                        false
                );
            }
            return new Precondition(true, null);
        }

        Matcher matcher = STRONG_ETAG_PATTERN.matcher(ifMatch.trim());
        if (!matcher.matches()) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "preferences.version.mismatch",
                    List.of("If-Match"),
                    false
            );
        }
        return new Precondition(false, Integer.parseInt(matcher.group(1)));
    }

    private String sha256Payload(UpdatePreferencesRequest request) {
        String canonical = request.uiLang()
                + "|" + request.taskLang()
                + "|" + request.feedbackLang()
                + "|" + request.zone();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm not available", ex);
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

    private record Precondition(boolean createOnly, Integer expectedRev) {
    }
}
