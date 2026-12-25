package com.ijca.modules.career.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.api.ActiveCareerTargetView;
import com.ijca.modules.career.api.CareerTargetPersonalizationGate;
import com.ijca.modules.career.api.CareerTargetResponse;
import com.ijca.modules.career.api.CareerTargetResult;
import com.ijca.modules.career.api.CareerTargetUseCase;
import com.ijca.modules.career.api.UpdateCareerTargetRequest;
import com.ijca.modules.career.domain.CareerLevel;
import com.ijca.modules.career.domain.CareerRoleCatalog;
import com.ijca.modules.career.domain.CareerTarget;
import com.ijca.modules.career.domain.CareerTargetValidationRules;
import com.ijca.modules.career.domain.JapaneseLevel;
import com.ijca.modules.career.infrastructure.CareerTargetRepository;
import com.ijca.modules.identity.api.AccountIdentityView;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdempotencyStoreCommand;
import com.ijca.modules.identity.api.IdentityAccountQuery;
import com.ijca.modules.identity.api.StoredIdempotencyResponse;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import com.ijca.shared.api.VersionPrecondition;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application Service cho FR-PRO-001 (UC-005, API-011: PUT /api/v1/me/target)
 * và cổng kiểm tra điều kiện tiên quyết BR-005 trước khi gọi AI cá nhân hóa.
 *
 * Tuân thủ Modular Monolith:
 * - Chỉ giao tiếp với module identity qua các cổng công khai IdentityAccountQuery và IdempotencyPort.
 * - Không truy cập trực tiếp AccountRepository hay IdempotencyRecordRepository.
 *
 * Bảo đảm toàn vẹn dữ liệu & đồng thời trên PostgreSQL:
 * - Tạo mới (If-None-Match: *): revision = 1, is_active = true.
 * - Cập nhật (If-Match: "vN"): hạ cờ is_active = false nguyên tử & flush trước khi chèn bản mới (revision = N + 1, is_active = true)
 *   để giữ nguyên lịch sử mục tiêu cũ, bảo toàn Composite FK từ profile_version và không vi phạm Partial Unique Index.
 * - Toàn bộ quá trình (hạ cờ cũ + chèn bản mới + ghi idempotency_record) nằm trong một @Transactional duy nhất.
 */
@Service
public class CareerTargetService implements CareerTargetUseCase, CareerTargetPersonalizationGate {

    static final String OPERATION_PUT_TARGET = "PUT /api/v1/me/target";

    private final IdentityAccountQuery identityAccountQuery;
    private final IdempotencyPort idempotencyPort;
    private final CareerTargetRepository careerTargetRepository;
    private final ObjectMapper objectMapper;
    private final CareerRoleCatalog roleCatalog;

    @Autowired
    public CareerTargetService(
            IdentityAccountQuery identityAccountQuery,
            IdempotencyPort idempotencyPort,
            CareerTargetRepository careerTargetRepository,
            ObjectMapper objectMapper
    ) {
        this(
                identityAccountQuery,
                idempotencyPort,
                careerTargetRepository,
                objectMapper,
                CareerRoleCatalog.defaultCatalog()
        );
    }

    public CareerTargetService(
            IdentityAccountQuery identityAccountQuery,
            IdempotencyPort idempotencyPort,
            CareerTargetRepository careerTargetRepository,
            ObjectMapper objectMapper,
            CareerRoleCatalog roleCatalog
    ) {
        this.identityAccountQuery = identityAccountQuery;
        this.idempotencyPort = idempotencyPort;
        this.careerTargetRepository = careerTargetRepository;
        this.objectMapper = objectMapper;
        this.roleCatalog = roleCatalog;
    }

    @Override
    @Transactional
    public CareerTargetResult upsertCareerTarget(
            UUID ownerId,
            UpdateCareerTargetRequest request,
            String idempotencyKey,
            String ifMatch,
            String ifNoneMatch
    ) {
        requireVerifiedActiveAccount(ownerId);

        String normalizedKey = IdempotencyHeaderSupport.requireValidKey(idempotencyKey);
        ValidatedTarget validated = validatePayload(request);
        VersionPrecondition precondition = VersionPrecondition.parse(
                ifMatch,
                ifNoneMatch,
                "career.target.precondition.required",
                "career.target.version.mismatch"
        );

        Instant now = Instant.now();
        String requestHash = IdempotencyHeaderSupport.sha256Canonical(
                validated.roleCode(),
                validated.level().name(),
                validated.japaneseLevel().name(),
                validated.goal()
        );

        Optional<StoredIdempotencyResponse> replayedOpt = idempotencyPort.findReplayOrRejectConflict(
                ownerId,
                OPERATION_PUT_TARGET,
                normalizedKey,
                requestHash,
                now
        );
        if (replayedOpt.isPresent()) {
            StoredIdempotencyResponse stored = replayedOpt.get();
            CareerTargetResponse cachedBody = deserializeResponse(stored.responseBodyJson());
            return new CareerTargetResult(cachedBody, stored.etag(), true);
        }

        CareerTarget savedTarget;
        if (precondition.createOnly()) {
            savedTarget = createFirstTarget(ownerId, validated, now);
        } else {
            savedTarget = createNextRevision(ownerId, validated, precondition.expectedRev(), now);
        }

        CareerTargetResponse responseBody = new CareerTargetResponse(savedTarget.getId(), savedTarget.getRev());
        String etag = savedTarget.toEtag();

        idempotencyPort.storeRecord(new IdempotencyStoreCommand(
                ownerId,
                OPERATION_PUT_TARGET,
                normalizedKey,
                requestHash,
                HttpStatus.OK.value(),
                etag,
                serializeResponse(responseBody),
                now
        ));

        return new CareerTargetResult(responseBody, etag, false);
    }

    @Override
    @Transactional(readOnly = true)
    public ActiveCareerTargetView requireCompleteTargetForPersonalization(UUID ownerId) {
        requireVerifiedActiveAccount(ownerId);

        CareerTarget active = careerTargetRepository.findByUserIdAndActiveTrue(ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "CAREER_TARGET_INCOMPLETE",
                        "career.target.required_for_personalization",
                        List.of("roleCode", "level", "japaneseLevel", "goal"),
                        false
                ));

        requireCompleteTargetFields(
                active.getRoleCode(),
                active.getLevel() != null ? active.getLevel().name() : null,
                active.getJapaneseLevel() != null ? active.getJapaneseLevel().name() : null,
                active.getGoal()
        );

        return new ActiveCareerTargetView(
                active.getId(),
                active.getRev(),
                active.getRoleCode(),
                active.getLevel().name(),
                active.getJapaneseLevel().name(),
                active.getGoal()
        );
    }

    @Override
    public void requireCompleteTargetFields(
            String roleCode,
            String level,
            String japaneseLevel,
            String goal
    ) {
        List<String> invalidFields = CareerTargetValidationRules.findInvalidFields(
                roleCode,
                level,
                japaneseLevel,
                goal,
                roleCatalog
        );
        if (!invalidFields.isEmpty()) {
            String messageKey = invalidFields.size() == 1 && "roleCode".equals(invalidFields.get(0))
                    ? "career.target.role_code.required_for_personalization"
                    : "career.target.required_for_personalization";
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "CAREER_TARGET_INCOMPLETE",
                    messageKey,
                    invalidFields,
                    false
            );
        }
    }

    private CareerTarget createFirstTarget(UUID ownerId, ValidatedTarget validated, Instant now) {
        if (careerTargetRepository.existsByUserId(ownerId)) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "career.target.already_exists",
                    List.of("If-None-Match"),
                    false
            );
        }

        CareerTarget created = new CareerTarget(
                UUID.randomUUID(),
                ownerId,
                validated.roleCode(),
                validated.level(),
                validated.japaneseLevel(),
                validated.goal(),
                1,
                true,
                now
        );

        try {
            return careerTargetRepository.saveAndFlush(created);
        } catch (DataIntegrityViolationException ex) {
            // Hai yêu cầu tạo đồng thời cùng If-None-Match: *
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "career.target.already_exists",
                    List.of("If-None-Match"),
                    false
            );
        }
    }

    private CareerTarget createNextRevision(
            UUID ownerId,
            ValidatedTarget validated,
            int expectedRev,
            Instant now
    ) {
        // 1. Hạ cờ is_active = false nguyên tử và flush trước để tránh xung đột Partial Unique Index
        //    đồng thời khóa hàng ở PostgreSQL giúp loại trừ xung đột hai cập nhật đồng thời.
        int deactivatedRows = careerTargetRepository.deactivateActiveIfRevisionMatches(ownerId, expectedRev);
        if (deactivatedRows == 0) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "career.target.version.mismatch",
                    List.of("If-Match"),
                    false
            );
        }

        // 2. Tạo bản ghi lịch sử mới với revision tiếp theo; giữ nguyên toàn bộ bản ghi cũ để bảo toàn tham chiếu.
        int nextRev = expectedRev + 1;
        CareerTarget nextTarget = new CareerTarget(
                UUID.randomUUID(),
                ownerId,
                validated.roleCode(),
                validated.level(),
                validated.japaneseLevel(),
                validated.goal(),
                nextRev,
                true,
                now
        );

        try {
            return careerTargetRepository.saveAndFlush(nextTarget);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "career.target.version.mismatch",
                    List.of("If-Match"),
                    false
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

        AccountIdentityView identity = identityAccountQuery.findAccountIdentity(ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.FORBIDDEN,
                        "ACCOUNT_FORBIDDEN",
                        "account.not_verified_or_inactive",
                        List.of(),
                        false
                ));

        if (!identity.isVerifiedActive()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ACCOUNT_FORBIDDEN",
                    "account.not_verified_or_inactive",
                    List.of(),
                    false
            );
        }
    }

    private ValidatedTarget validatePayload(UpdateCareerTargetRequest request) {
        if (request == null) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "career.target.validation.failed",
                    List.of("roleCode", "level", "japaneseLevel", "goal"),
                    false
            );
        }

        List<String> invalidFields = CareerTargetValidationRules.findInvalidFields(
                request.roleCode(),
                request.level(),
                request.japaneseLevel(),
                request.goal(),
                roleCatalog
        );

        if (!invalidFields.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "career.target.validation.failed",
                    invalidFields,
                    false
            );
        }

        return new ValidatedTarget(
                CareerRoleCatalog.normalizeCode(request.roleCode()),
                CareerLevel.valueOf(request.level()),
                JapaneseLevel.valueOf(request.japaneseLevel()),
                CareerTargetValidationRules.normalizeGoal(request.goal())
        );
    }

    private String serializeResponse(CareerTargetResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize CareerTargetResponse", ex);
        }
    }

    private CareerTargetResponse deserializeResponse(String json) {
        try {
            return objectMapper.readValue(json, CareerTargetResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize cached CareerTargetResponse", ex);
        }
    }

    private record ValidatedTarget(
            String roleCode,
            CareerLevel level,
            JapaneseLevel japaneseLevel,
            String goal
    ) {
    }
}
