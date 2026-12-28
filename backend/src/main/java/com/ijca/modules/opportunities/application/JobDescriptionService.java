package com.ijca.modules.opportunities.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.api.CareerTargetPersonalizationGate;
import com.ijca.modules.identity.api.AccountIdentityView;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdempotencyStoreCommand;
import com.ijca.modules.identity.api.IdentityAccountQuery;
import com.ijca.modules.identity.api.StoredIdempotencyResponse;
import com.ijca.modules.opportunities.api.ApproveJdRequirementsRequest;
import com.ijca.modules.opportunities.api.ApproveJdRequirementsResponse;
import com.ijca.modules.opportunities.api.ApprovedJdRequirementItem;
import com.ijca.modules.opportunities.api.CreateJobDescriptionRequest;
import com.ijca.modules.opportunities.api.CreateJobDescriptionResponse;
import com.ijca.modules.opportunities.api.JdContentPermissionPort;
import com.ijca.modules.opportunities.api.JdExtractionResultView;
import com.ijca.modules.opportunities.api.JdRequirementDecisionView;
import com.ijca.modules.opportunities.api.JdRequirementItem;
import com.ijca.modules.opportunities.api.JobDescriptionUseCase;
import com.ijca.modules.opportunities.api.JobStatusResponse;
import com.ijca.modules.opportunities.api.ReviewRequirementInput;
import com.ijca.modules.opportunities.domain.JdExtractionJob;
import com.ijca.modules.opportunities.domain.JdJobState;
import com.ijca.modules.opportunities.domain.JdRequirement;
import com.ijca.modules.opportunities.domain.JdRequirementCategory;
import com.ijca.modules.opportunities.domain.JdRequirementDecision;
import com.ijca.modules.opportunities.domain.JdRequirementDecisionType;
import com.ijca.modules.opportunities.domain.JdValidationRules;
import com.ijca.modules.opportunities.domain.JdVersion;
import com.ijca.modules.opportunities.domain.LocalSimulatedJdExtractor;
import com.ijca.modules.opportunities.domain.LocalSimulatedJdExtractor.ExtractedRequirement;
import com.ijca.modules.opportunities.infrastructure.JdExtractionJobRepository;
import com.ijca.modules.opportunities.infrastructure.JdRequirementDecisionRepository;
import com.ijca.modules.opportunities.infrastructure.JdRequirementRepository;
import com.ijca.modules.opportunities.infrastructure.JdVersionRepository;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application Service cho T007 & T008 (FR-JD-001, UC-010, API-025, API-015 & AUX-013).
 *
 * Modular Monolith:
 * - Chỉ gọi qua cổng công khai: IdentityAccountQuery, IdempotencyPort, CareerTargetPersonalizationGate, JdContentPermissionPort.
 * - Không truy cập trực tiếp Repository nội bộ của identity hay career.
 * - Bảo toàn nguyên văn original_text (giữ xuống dòng, khoảng trắng, Unicode, emoji).
 * - Mọi phiên bản JD mới đều bất biến (append-only cùng root_id, rev tăng dần, parent_id nối bản cũ);
 *   không ghi đè bản cũ hay kết quả job cũ.
 */
@Service
public class JobDescriptionService implements JobDescriptionUseCase {

    static final String OPERATION_POST_JD = "POST /api/v1/job-descriptions";
    static final int MAX_APPROVED_REQUIREMENTS = 100;
    static final int MAX_CRITERION_LENGTH = 500;

    private final IdentityAccountQuery identityAccountQuery;
    private final IdempotencyPort idempotencyPort;
    private final CareerTargetPersonalizationGate careerTargetPersonalizationGate;
    private final JdContentPermissionPort jdContentPermissionPort;
    private final JdVersionRepository jdVersionRepository;
    private final JdRequirementRepository jdRequirementRepository;
    private final JdRequirementDecisionRepository jdRequirementDecisionRepository;
    private final JdExtractionJobRepository jdExtractionJobRepository;
    private final ObjectMapper objectMapper;

    public JobDescriptionService(
            IdentityAccountQuery identityAccountQuery,
            IdempotencyPort idempotencyPort,
            CareerTargetPersonalizationGate careerTargetPersonalizationGate,
            JdContentPermissionPort jdContentPermissionPort,
            JdVersionRepository jdVersionRepository,
            JdRequirementRepository jdRequirementRepository,
            JdRequirementDecisionRepository jdRequirementDecisionRepository,
            JdExtractionJobRepository jdExtractionJobRepository,
            ObjectMapper objectMapper
    ) {
        this.identityAccountQuery = identityAccountQuery;
        this.idempotencyPort = idempotencyPort;
        this.careerTargetPersonalizationGate = careerTargetPersonalizationGate;
        this.jdContentPermissionPort = jdContentPermissionPort;
        this.jdVersionRepository = jdVersionRepository;
        this.jdRequirementRepository = jdRequirementRepository;
        this.jdRequirementDecisionRepository = jdRequirementDecisionRepository;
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
        requireActiveJdContentPermission(ownerId);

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
            return deserializeJson(replayOpt.get().responseBodyJson(), CreateJobDescriptionResponse.class);
        }

        // Lưu nguyên văn JD (không cắt khoảng trắng / xuống dòng) và khởi tạo job ở trạng thái QUEUED (chưa hoàn tất)
        UUID jdVersionId = UUID.randomUUID();
        JdVersion jdVersion = new JdVersion(
                jdVersionId,
                ownerId,
                jdVersionId,
                null,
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
                serializeJson(responseBody),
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
                        null,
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

    @Override
    @Transactional
    public ApproveJdRequirementsResponse approveJobDescriptionRequirements(
            UUID ownerId,
            UUID jdVersionId,
            ApproveJdRequirementsRequest request,
            String idempotencyKey,
            String ifMatch
    ) {
        // 1. Kiểm tra xác thực, quyền và cổng nghiệp vụ TRƯỚC khi phát lại Idempotency-Key
        requireVerifiedActiveAccount(ownerId);
        String normalizedKey = IdempotencyHeaderSupport.requireValidKey(idempotencyKey);
        careerTargetPersonalizationGate.requireCompleteTargetForPersonalization(ownerId);
        requireActiveJdContentPermission(ownerId);

        if (jdVersionId == null) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "RESOURCE_NOT_FOUND",
                    "jd.not_found",
                    List.of("id"),
                    false
            );
        }

        // 2. Xác minh phiên bản gốc thuộc chủ sở hữu (khác chủ hoặc không tồn tại -> 404 theo BR-004)
        JdVersion baseVersion = jdVersionRepository.findByIdAndUserId(jdVersionId, ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "jd.not_found",
                        List.of("id"),
                        false
                ));

        // 3. Kiểm tra chặt chẽ schema AUX-013 (0–100 dòng, additionalProperties: false, không trùng ID)
        List<ValidatedReviewItem> validatedItems = validateApproveRequest(request);

        // 4. Khóa bi quan hàng gốc (root_id) để tuần tự hóa các lần chốt đồng thời trên cùng một JD
        jdVersionRepository.findByIdAndUserIdForUpdate(baseVersion.getRootId(), ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "jd.not_found",
                        List.of("id"),
                        false
                ));

        Instant now = Instant.now();
        String operation = "PUT /api/v1/job-descriptions/" + jdVersionId + "/requirements";
        String requestHash = buildApproveRequestHash(validatedItems);

        // 5. Phát lại Idempotency-Key (24 giờ) hoặc trả 409 IDEMPOTENCY_CONFLICT nếu khác nội dung
        Optional<StoredIdempotencyResponse> replayOpt = idempotencyPort.findReplayOrRejectConflict(
                ownerId,
                operation,
                normalizedKey,
                requestHash,
                now
        );
        if (replayOpt.isPresent()) {
            return deserializeJson(replayOpt.get().responseBodyJson(), ApproveJdRequirementsResponse.class);
        }

        // 6. Chống ghi đè đồng thời theo phiên bản gốc {id} và ETag tùy chọn If-Match (BR-030 + AUX-013)
        int latestRev = jdVersionRepository.findMaxRevByRootIdAndUserId(baseVersion.getRootId(), ownerId);
        boolean hasIfMatch = ifMatch != null && !ifMatch.isBlank();
        if (hasIfMatch) {
            String expectedEtag = "\"v" + latestRev + "\"";
            if (baseVersion.getRev() < latestRev || !matchesEtag(ifMatch, expectedEtag)) {
                throw new ApiException(
                        HttpStatus.PRECONDITION_FAILED,
                        "VERSION_CONFLICT",
                        "jd.version.conflict",
                        List.of("If-Match"),
                        false
                );
            }
        } else if (baseVersion.getRev() < latestRev) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "VERSION_CONFLICT",
                    "jd.version.conflict",
                    List.of("id"),
                    false
            );
        }

        // 7. Đối chiếu chủ sở hữu, phiên bản của từng ID nguồn và xác minh trích dẫn nguyên văn phía server
        List<JdRequirement> baseRequirements = jdRequirementRepository
                .findAllByUserIdAndJdVersionIdOrderBySeqAsc(ownerId, baseVersion.getId());
        Map<UUID, JdRequirement> baseById = new HashMap<>();
        for (JdRequirement baseReq : baseRequirements) {
            baseById.put(baseReq.getId(), baseReq);
        }

        String originalText = baseVersion.getOriginalText();
        List<ResolvedReviewItem> resolvedItems = new ArrayList<>(validatedItems.size());

        for (int i = 0; i < validatedItems.size(); i++) {
            ValidatedReviewItem item = validatedItems.get(i);
            JdRequirement sourceReq = null;
            if (item.sourceId() != null) {
                sourceReq = baseById.get(item.sourceId());
                if (sourceReq == null) {
                    // Nếu ID tồn tại thuộc cùng chủ nhưng ở phiên bản khác -> 422; khác chủ hoặc không tồn tại -> 404 (BR-004)
                    if (jdRequirementRepository.findByIdAndUserId(item.sourceId(), ownerId).isPresent()) {
                        throw new ApiException(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                "REQUIREMENT_VERSION_MISMATCH",
                                "jd.requirement.version_mismatch",
                                List.of("requirements[" + i + "].id"),
                                false
                        );
                    }
                    throw new ApiException(
                            HttpStatus.NOT_FOUND,
                            "RESOURCE_NOT_FOUND",
                            "jd.requirement.not_found",
                            List.of("requirements[" + i + "].id"),
                            false
                    );
                }
            }

            Integer startOffset;
            Integer endOffset;
            if (item.quote().isEmpty()) {
                if (item.category() != JdRequirementCategory.UNCLEAR) {
                    throw new ApiException(
                            HttpStatus.UNPROCESSABLE_ENTITY,
                            "VALIDATION_FAILED",
                            "jd.requirement.quote_required",
                            List.of("requirements[" + i + "].quote"),
                            false
                    );
                }
                startOffset = null;
                endOffset = null;
            } else {
                // Giữ chính xác vị trí đoạn nguồn cũ nếu trích dẫn khớp nguyên văn dòng nguồn (hỗ trợ câu lặp)
                if (sourceReq != null
                        && item.quote().equals(sourceReq.getQuote())
                        && sourceReq.getStartOffset() != null
                        && sourceReq.getEndOffset() != null
                        && sourceReq.getEndOffset() <= originalText.length()
                        && originalText.substring(sourceReq.getStartOffset(), sourceReq.getEndOffset())
                        .equals(item.quote())) {
                    startOffset = sourceReq.getStartOffset();
                    endOffset = sourceReq.getEndOffset();
                } else {
                    int idx = originalText.indexOf(item.quote());
                    if (idx < 0) {
                        throw new ApiException(
                                HttpStatus.UNPROCESSABLE_ENTITY,
                                "VALIDATION_FAILED",
                                "jd.requirement.quote_not_found",
                                List.of("requirements[" + i + "].quote"),
                                false
                        );
                    }
                    startOffset = idx;
                    endOffset = idx + item.quote().length();
                }
            }

            String skillCode = (sourceReq != null && item.quote().equals(sourceReq.getQuote()))
                    ? sourceReq.getSkillCode()
                    : null;

            resolvedItems.add(new ResolvedReviewItem(
                    sourceReq,
                    item.category(),
                    item.text(),
                    item.quote(),
                    startOffset,
                    endOffset,
                    skillCode
            ));
        }

        // 8. Ghi nguyên tử phiên bản mới (cùng root_id, rev mới, parent_id, approved_at), dòng đã duyệt & lịch sử quyết định
        UUID newVersionId = UUID.randomUUID();
        int newRev = latestRev + 1;
        JdVersion approvedVersion = new JdVersion(
                newVersionId,
                ownerId,
                baseVersion.getRootId(),
                baseVersion.getId(),
                newRev,
                baseVersion.getOriginalText(),
                baseVersion.getSourceUrl(),
                baseVersion.getTaskLang(),
                baseVersion.getFeedbackLang(),
                now,
                now
        );
        jdVersionRepository.saveAndFlush(approvedVersion);

        List<JdRequirement> approvedEntities = new ArrayList<>(resolvedItems.size());
        Map<UUID, JdRequirement> matchedTargetBySourceId = new HashMap<>();
        List<JdRequirement> addedEntities = new ArrayList<>();

        int reqSeq = 1;
        for (ResolvedReviewItem resolved : resolvedItems) {
            UUID sourceId = resolved.sourceReq() != null ? resolved.sourceReq().getId() : null;
            JdRequirement entity = new JdRequirement(
                    UUID.randomUUID(),
                    ownerId,
                    newVersionId,
                    reqSeq++,
                    resolved.category(),
                    resolved.text(),
                    resolved.quote(),
                    resolved.startOffset(),
                    resolved.endOffset(),
                    resolved.skillCode(),
                    false, // Đã duyệt (không còn nháp)
                    sourceId,
                    now
            );
            approvedEntities.add(entity);
            if (sourceId != null) {
                matchedTargetBySourceId.put(sourceId, entity);
            } else {
                addedEntities.add(entity);
            }
        }
        if (!approvedEntities.isEmpty()) {
            jdRequirementRepository.saveAllAndFlush(approvedEntities);
        }

        // Lưu truy vết quyết định cho từng dòng nguồn (CONFIRMED / EDITED / REMOVED) và dòng thêm mới (ADDED)
        List<JdRequirementDecision> decisions = new ArrayList<>();
        int decisionSeq = 1;
        int confirmedCount = 0;
        int editedCount = 0;
        int removedCount = 0;
        int addedCount = 0;

        for (JdRequirement sourceReq : baseRequirements) {
            JdRequirement targetReq = matchedTargetBySourceId.get(sourceReq.getId());
            if (targetReq == null) {
                removedCount++;
                decisions.add(new JdRequirementDecision(
                        UUID.randomUUID(),
                        ownerId,
                        newVersionId,
                        baseVersion.getId(),
                        decisionSeq++,
                        sourceReq.getId(),
                        null,
                        JdRequirementDecisionType.REMOVED,
                        now
                ));
            } else {
                boolean unchanged = sourceReq.getCategory() == targetReq.getCategory()
                        && sourceReq.getCriterion().equals(targetReq.getCriterion())
                        && sourceReq.getQuote().equals(targetReq.getQuote());
                JdRequirementDecisionType type = unchanged
                        ? JdRequirementDecisionType.CONFIRMED
                        : JdRequirementDecisionType.EDITED;
                if (unchanged) {
                    confirmedCount++;
                } else {
                    editedCount++;
                }
                decisions.add(new JdRequirementDecision(
                        UUID.randomUUID(),
                        ownerId,
                        newVersionId,
                        baseVersion.getId(),
                        decisionSeq++,
                        sourceReq.getId(),
                        targetReq.getId(),
                        type,
                        now
                ));
            }
        }

        for (JdRequirement addedReq : addedEntities) {
            addedCount++;
            decisions.add(new JdRequirementDecision(
                    UUID.randomUUID(),
                    ownerId,
                    newVersionId,
                    baseVersion.getId(),
                    decisionSeq++,
                    null,
                    addedReq.getId(),
                    JdRequirementDecisionType.ADDED,
                    now
            ));
        }

        if (!decisions.isEmpty()) {
            jdRequirementDecisionRepository.saveAllAndFlush(decisions);
        }

        List<ApprovedJdRequirementItem> responseItems = approvedEntities.stream()
                .map(req -> new ApprovedJdRequirementItem(
                        req.getId(),
                        req.getSourceRequirementId(),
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

        List<JdRequirementDecisionView> decisionViews = decisions.stream()
                .map(d -> new JdRequirementDecisionView(
                        d.getId(),
                        d.getSeq(),
                        d.getDecision().name(),
                        d.getSourceRequirementId(),
                        d.getTargetRequirementId()
                ))
                .toList();

        ApproveJdRequirementsResponse responseBody = new ApproveJdRequirementsResponse(
                approvedVersion.getId(),
                approvedVersion.getRootId(),
                approvedVersion.getParentId(),
                approvedVersion.getRev(),
                approvedVersion.getOriginalText(),
                approvedVersion.getSourceUrl(),
                approvedVersion.getTaskLang(),
                approvedVersion.getFeedbackLang(),
                approvedVersion.getApprovedAt(),
                false,
                responseItems,
                decisionViews,
                confirmedCount,
                editedCount,
                removedCount,
                addedCount
        );

        idempotencyPort.storeRecord(new IdempotencyStoreCommand(
                ownerId,
                operation,
                normalizedKey,
                requestHash,
                HttpStatus.OK.value(),
                "\"v" + newRev + "\"",
                serializeJson(responseBody),
                now
        ));

        return responseBody;
    }

    private List<ValidatedReviewItem> validateApproveRequest(ApproveJdRequirementsRequest request) {
        if (request == null) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "jd.review.validation.failed",
                    List.of("requirements"),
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

        List<ReviewRequirementInput> items = request.requirements();
        if (items == null || items.size() > MAX_APPROVED_REQUIREMENTS) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "jd.review.validation.failed",
                    List.of("requirements"),
                    false
            );
        }

        List<ValidatedReviewItem> validated = new ArrayList<>(items.size());
        Set<UUID> seenSourceIds = new HashSet<>();

        for (int i = 0; i < items.size(); i++) {
            ReviewRequirementInput item = items.get(i);
            String prefix = "requirements[" + i + "]";
            if (item == null) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "VALIDATION_FAILED",
                        "jd.review.validation.failed",
                        List.of(prefix),
                        false
                );
            }
            if (!item.unknownFields().isEmpty()) {
                List<String> unknownPaths = item.unknownFields().keySet().stream()
                        .map(field -> prefix + "." + field)
                        .toList();
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "VALIDATION_FAILED",
                        "jd.unknown_fields_not_allowed",
                        unknownPaths,
                        false
                );
            }

            List<String> invalidFields = new ArrayList<>();
            JdRequirementCategory category = parseCategory(item.category());
            if (category == null) {
                invalidFields.add(prefix + ".category");
            }

            String text = item.text();
            if (text == null || text.isBlank() || JdValidationRules.countCodePoints(text) > MAX_CRITERION_LENGTH) {
                invalidFields.add(prefix + ".text");
            }

            if (item.quote() == null) {
                invalidFields.add(prefix + ".quote");
            } else if (item.quote().isEmpty() && category != null && category != JdRequirementCategory.UNCLEAR) {
                invalidFields.add(prefix + ".quote");
            }

            if (item.id() != null && !seenSourceIds.add(item.id())) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "VALIDATION_FAILED",
                        "jd.requirement.duplicate_id",
                        List.of(prefix + ".id"),
                        false
                );
            }

            if (!invalidFields.isEmpty()) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "VALIDATION_FAILED",
                        "jd.review.validation.failed",
                        invalidFields,
                        false
                );
            }

            validated.add(new ValidatedReviewItem(
                    item.id(),
                    category,
                    text.trim(),
                    item.quote()
            ));
        }

        return validated;
    }

    private static JdRequirementCategory parseCategory(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return JdRequirementCategory.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static String buildApproveRequestHash(List<ValidatedReviewItem> items) {
        String[] parts = new String[items.size() * 4 + 1];
        parts[0] = String.valueOf(items.size());
        int idx = 1;
        for (ValidatedReviewItem item : items) {
            parts[idx++] = item.sourceId() != null ? item.sourceId().toString() : "";
            parts[idx++] = item.category().name();
            parts[idx++] = item.text();
            parts[idx++] = item.quote();
        }
        return IdempotencyHeaderSupport.sha256Canonical(parts);
    }

    private static boolean matchesEtag(String ifMatchHeader, String expectedStrongEtag) {
        if (ifMatchHeader == null || ifMatchHeader.isBlank()) {
            return false;
        }
        String trimmed = ifMatchHeader.trim();
        if ("*".equals(trimmed)) {
            return true;
        }
        String normalized = trimmed.startsWith("W/") ? trimmed.substring(2).trim() : trimmed;
        return normalized.equals(expectedStrongEtag);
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

    private void requireActiveJdContentPermission(UUID ownerId) {
        if (!jdContentPermissionPort.hasActiveJdContentPermission(ownerId)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "CONTENT_PERMISSION_REQUIRED",
                    "jd.content_permission.required",
                    List.of(),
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

    private String serializeJson(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize response JSON", ex);
        }
    }

    private <T> T deserializeJson(String json, Class<T> type) {
        try {
            return objectMapper.readValue(json, type);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize cached response JSON", ex);
        }
    }

    private record ValidatedJdInput(
            String originalText,
            String sourceUrl,
            String taskLang,
            String feedbackLang
    ) {
    }

    private record ValidatedReviewItem(
            UUID sourceId,
            JdRequirementCategory category,
            String text,
            String quote
    ) {
    }

    private record ResolvedReviewItem(
            JdRequirement sourceReq,
            JdRequirementCategory category,
            String text,
            String quote,
            Integer startOffset,
            Integer endOffset,
            String skillCode
    ) {
    }
}
