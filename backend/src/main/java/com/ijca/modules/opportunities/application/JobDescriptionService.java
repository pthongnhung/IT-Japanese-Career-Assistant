package com.ijca.modules.opportunities.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.api.CareerTargetPersonalizationGate;
import com.ijca.modules.identity.api.AccountIdentityView;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdempotencyStoreCommand;
import com.ijca.modules.identity.api.IdentityAccountQuery;
import com.ijca.modules.identity.api.StoredIdempotencyResponse;
import com.ijca.modules.opportunities.api.CreateJobDescriptionRequest;
import com.ijca.modules.opportunities.api.CreateJobDescriptionResponse;
import com.ijca.modules.opportunities.api.JdContentPermissionPort;
import com.ijca.modules.opportunities.api.JdExtractionResultView;
import com.ijca.modules.opportunities.api.JdRequirementItem;
import com.ijca.modules.opportunities.api.JobDescriptionUseCase;
import com.ijca.modules.opportunities.api.JobStatusResponse;
import com.ijca.modules.opportunities.domain.JdExtractionJob;
import com.ijca.modules.opportunities.domain.JdJobState;
import com.ijca.modules.opportunities.domain.JdRequirement;
import com.ijca.modules.opportunities.domain.JdValidationRules;
import com.ijca.modules.opportunities.domain.JdVersion;
import com.ijca.modules.opportunities.domain.LocalSimulatedJdExtractor;
import com.ijca.modules.opportunities.domain.LocalSimulatedJdExtractor.ExtractedRequirement;
import com.ijca.modules.opportunities.infrastructure.JdExtractionJobRepository;
import com.ijca.modules.opportunities.infrastructure.JdRequirementRepository;
import com.ijca.modules.opportunities.infrastructure.JdVersionRepository;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application Service cho T007 (FR-JD-001, UC-010, API-025 & API-015 mô phỏng cục bộ).
 *
 * Modular Monolith:
 * - Chỉ gọi qua cổng công khai: IdentityAccountQuery, IdempotencyPort, CareerTargetPersonalizationGate, JdContentPermissionPort.
 * - Không truy cập trực tiếp Repository nội bộ của identity hay career.
 * - Bảo toàn nguyên văn original_text (giữ xuống dòng, khoảng trắng, Unicode, emoji).
 * - Không thực thi chỉ dẫn trong JD, không truy cập sourceUrl và không lấy trình độ ứng viên điền vào JD (TC-050, BR-029).
 */
@Service
public class JobDescriptionService implements JobDescriptionUseCase {

    static final String OPERATION_POST_JD = "POST /api/v1/job-descriptions";

    private final IdentityAccountQuery identityAccountQuery;
    private final IdempotencyPort idempotencyPort;
    private final CareerTargetPersonalizationGate careerTargetPersonalizationGate;
    private final JdContentPermissionPort jdContentPermissionPort;
    private final JdVersionRepository jdVersionRepository;
    private final JdRequirementRepository jdRequirementRepository;
    private final JdExtractionJobRepository jdExtractionJobRepository;
    private final ObjectMapper objectMapper;

    public JobDescriptionService(
            IdentityAccountQuery identityAccountQuery,
            IdempotencyPort idempotencyPort,
            CareerTargetPersonalizationGate careerTargetPersonalizationGate,
            JdContentPermissionPort jdContentPermissionPort,
            JdVersionRepository jdVersionRepository,
            JdRequirementRepository jdRequirementRepository,
            JdExtractionJobRepository jdExtractionJobRepository,
            ObjectMapper objectMapper
    ) {
        this.identityAccountQuery = identityAccountQuery;
        this.idempotencyPort = idempotencyPort;
        this.careerTargetPersonalizationGate = careerTargetPersonalizationGate;
        this.jdContentPermissionPort = jdContentPermissionPort;
        this.jdVersionRepository = jdVersionRepository;
        this.jdRequirementRepository = jdRequirementRepository;
        this.jdExtractionJobRepository = jdExtractionJobRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public CreateJobDescriptionResponse submitJobDescription(
            UUID ownerId,
            CreateJobDescriptionRequest request,
            String idempotencyKey
    ) {
        requireVerifiedActiveAccount(ownerId);

        String normalizedKey = IdempotencyHeaderSupport.requireValidKey(idempotencyKey);
        ValidatedJdInput validated = validateRequest(request);

        // BR-005: Yêu cầu đủ mục tiêu trước khi phân tích JD cá nhân hóa (trả 422 CAREER_TARGET_INCOMPLETE nếu thiếu)
        careerTargetPersonalizationGate.requireCompleteTargetForPersonalization(ownerId);

        // BR-006 & BR-018: Kiểm tra quyền xác nhận cung cấp/sử dụng nội dung JD phía máy chủ
        if (!jdContentPermissionPort.hasActiveJdContentPermission(ownerId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "CONTENT_PERMISSION_REQUIRED",
                    "jd.content_permission.required",
                    List.of(),
                    false
            );
        }

        Instant now = Instant.now();
        String requestHash = IdempotencyHeaderSupport.sha256Canonical(
                validated.originalText(),
                validated.sourceUrl() != null ? validated.sourceUrl() : "",
                validated.taskLang(),
                validated.feedbackLang()
        );

        Optional<StoredIdempotencyResponse> replayOpt = idempotencyPort.findReplayOrRejectConflict(
                ownerId,
                OPERATION_POST_JD,
                normalizedKey,
                requestHash,
                now
        );
        if (replayOpt.isPresent()) {
            return deserializeCreateResponse(replayOpt.get().responseBodyJson());
        }

        // Lưu nguyên văn JD (không cắt khoảng trắng / xuống dòng) và khởi tạo job ở trạng thái QUEUED (chưa hoàn tất)
        UUID jdVersionId = UUID.randomUUID();
        JdVersion jdVersion = new JdVersion(
                jdVersionId,
                ownerId,
                jdVersionId,
                1,
                validated.originalText(),
                validated.sourceUrl(),
                validated.taskLang(),
                validated.feedbackLang(),
                null, // T007 chỉ tạo bản nháp; approved_at dành cho T008
                now
        );
        jdVersionRepository.saveAndFlush(jdVersion);

        UUID jobId = UUID.randomUUID();
        JdExtractionJob job = new JdExtractionJob(
                jobId,
                ownerId,
                jdVersionId,
                JdJobState.QUEUED,
                null,
                2,
                now,
                now
        );
        jdExtractionJobRepository.saveAndFlush(job);

        CreateJobDescriptionResponse responseBody = new CreateJobDescriptionResponse(jdVersionId, jobId);

        idempotencyPort.storeRecord(new IdempotencyStoreCommand(
                ownerId,
                OPERATION_POST_JD,
                normalizedKey,
                requestHash,
                HttpStatus.ACCEPTED.value(),
                null,
                serializeCreateResponse(responseBody),
                now
        ));

        return responseBody;
    }

    @Override
    @Transactional
    public JobStatusResponse getExtractionJobStatus(UUID ownerId, UUID jobId) {
        requireVerifiedActiveAccount(ownerId);

        // BR-004 & TC-030: Khác chủ hoặc không tồn tại đều trả 404, không lộ loại tác vụ hay chủ sở hữu
        JdExtractionJob job = jdExtractionJobRepository.findByIdAndUserId(jobId, ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "job.not_found",
                        List.of("id"),
                        false
                ));

        JdVersion jdVersion = jdVersionRepository.findByIdAndUserId(job.getJdVersionId(), ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "job.not_found",
                        List.of("id"),
                        false
                ));

        // Khi tác vụ còn ở QUEUED, thực thi bộ trích xuất mô phỏng cục bộ (không gọi mạng, không dùng hồ sơ ứng viên)
        if (job.getState() == JdJobState.QUEUED) {
            Instant now = Instant.now();
            List<ExtractedRequirement> extracted = LocalSimulatedJdExtractor.extract(
                    jdVersion.getOriginalText(),
                    jdVersion.getFeedbackLang()
            );

            List<JdRequirement> entities = new ArrayList<>();
            int seq = 1;
            for (ExtractedRequirement item : extracted) {
                entities.add(new JdRequirement(
                        UUID.randomUUID(),
                        ownerId,
                        jdVersion.getId(),
                        seq++,
                        item.category(),
                        item.criterion(),
                        item.quote(),
                        item.startOffset(),
                        item.endOffset(),
                        item.skillCode(),
                        true, // luôn ở trạng thái nháp ở T007
                        now
                ));
            }
            jdRequirementRepository.saveAllAndFlush(entities);
            job.markSucceeded(now);
            jdExtractionJobRepository.saveAndFlush(job);
        }

        if (job.getState() == JdJobState.SUCCEEDED) {
            List<JdRequirementItem> requirements = jdRequirementRepository
                    .findAllByUserIdAndJdVersionIdOrderBySeqAsc(ownerId, jdVersion.getId())
                    .stream()
                    .map(req -> new JdRequirementItem(
                            req.getId(),
                            req.getSeq(),
                            req.getCategory().name(),
                            req.getCriterion(),
                            req.getQuote(),
                            req.getStartOffset(),
                            req.getEndOffset(),
                            req.getSkillCode(),
                            req.isDraft()
                    ))
                    .toList();

            JdExtractionResultView resultView = new JdExtractionResultView(
                    jdVersion.getId(),
                    jdVersion.getRootId(),
                    jdVersion.getRev(),
                    jdVersion.getOriginalText(),
                    jdVersion.getSourceUrl(),
                    jdVersion.getTaskLang(),
                    jdVersion.getFeedbackLang(),
                    jdVersion.getApprovedAt(),
                    jdVersion.getApprovedAt() == null,
                    requirements
            );
            return new JobStatusResponse(
                    job.getId(),
                    job.getState().name(),
                    resultView,
                    null,
                    null
            );
        }

        return new JobStatusResponse(
                job.getId(),
                job.getState().name(),
                null,
                job.getErrorCode(),
                job.getRetryAfter()
        );
    }

    private ValidatedJdInput validateRequest(CreateJobDescriptionRequest request) {
        if (request == null) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "jd.validation.failed",
                    List.of("text", "taskLang", "feedbackLang"),
                    false
            );
        }

        if (!request.unknownFields().isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "jd.unknown_fields_not_allowed",
                    List.copyOf(request.unknownFields().keySet()),
                    false
            );
        }

        List<String> invalidFields = new ArrayList<>();
        if (!JdValidationRules.isValidJdText(request.text())) {
            invalidFields.add("text");
        }
        String normalizedUrl = request.sourceUrl() != null && !request.sourceUrl().isEmpty()
                ? request.sourceUrl().trim()
                : null;
        if (!JdValidationRules.isValidOptionalHttpsUrl(request.sourceUrl())) {
            invalidFields.add("sourceUrl");
        }
        if (!JdValidationRules.isValidLang(request.taskLang())) {
            invalidFields.add("taskLang");
        }
        if (!JdValidationRules.isValidLang(request.feedbackLang())) {
            invalidFields.add("feedbackLang");
        }

        if (!invalidFields.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "jd.validation.failed",
                    invalidFields,
                    false
            );
        }

        return new ValidatedJdInput(
                request.text(), // Giữ nguyên văn từng ký tự
                normalizedUrl,
                request.taskLang(),
                request.feedbackLang()
        );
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

    private String serializeCreateResponse(CreateJobDescriptionResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize CreateJobDescriptionResponse", ex);
        }
    }

    private CreateJobDescriptionResponse deserializeCreateResponse(String json) {
        try {
            return objectMapper.readValue(json, CreateJobDescriptionResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize cached CreateJobDescriptionResponse", ex);
        }
    }

    private record ValidatedJdInput(
            String originalText,
            String sourceUrl,
            String taskLang,
            String feedbackLang
    ) {
    }
}
