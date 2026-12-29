package com.ijca.modules.opportunities.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.api.CareerMatchEvidencePort;
import com.ijca.modules.career.api.CareerTargetPersonalizationGate;
import com.ijca.modules.career.api.CareerTargetSnapshot;
import com.ijca.modules.career.api.ProfileFactItem;
import com.ijca.modules.career.api.ProfileMatchSnapshot;
import com.ijca.modules.career.api.ProfileProjectItem;
import com.ijca.modules.identity.api.AccountIdentityView;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdempotencyStoreCommand;
import com.ijca.modules.identity.api.IdentityAccountQuery;
import com.ijca.modules.identity.api.StoredIdempotencyResponse;
import com.ijca.modules.opportunities.api.ApproveJdRequirementsRequest;
import com.ijca.modules.opportunities.api.ApproveJdRequirementsResponse;
import com.ijca.modules.opportunities.api.ApprovedJdRequirementItem;
import com.ijca.modules.opportunities.api.CreateJdMatchRequest;
import com.ijca.modules.opportunities.api.CreateJdMatchResponse;
import com.ijca.modules.opportunities.api.CreateJobDescriptionRequest;
import com.ijca.modules.opportunities.api.CreateJobDescriptionResponse;
import com.ijca.modules.opportunities.api.JdContentPermissionPort;
import com.ijca.modules.opportunities.api.JdExtractionResultView;
import com.ijca.modules.opportunities.api.JdRequirementDecisionView;
import com.ijca.modules.opportunities.api.JdRequirementItem;
import com.ijca.modules.opportunities.api.JobDescriptionUseCase;
import com.ijca.modules.opportunities.api.JobStatusResponse;
import com.ijca.modules.opportunities.api.MatchEvidenceView;
import com.ijca.modules.opportunities.api.MatchResultItemView;
import com.ijca.modules.opportunities.api.ReviewRequirementInput;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.CandidateEvidenceInput;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.CertEvidenceInput;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.EvaluatedRequirement;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.EvaluationSummary;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.EvidenceCitation;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.FactEvidenceInput;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.ProjectEvidenceInput;
import com.ijca.modules.opportunities.domain.JdEvidenceMatchingEngine.WorkEvidenceInput;
import com.ijca.modules.opportunities.domain.JdExtractionJob;
import com.ijca.modules.opportunities.domain.JdJobState;
import com.ijca.modules.opportunities.domain.JdMatchStatus;
import com.ijca.modules.opportunities.domain.JdRequirement;
import com.ijca.modules.opportunities.domain.JdRequirementCategory;
import com.ijca.modules.opportunities.domain.JdRequirementDecision;
import com.ijca.modules.opportunities.domain.JdRequirementDecisionType;
import com.ijca.modules.opportunities.domain.JdValidationRules;
import com.ijca.modules.opportunities.domain.JdVersion;
import com.ijca.modules.opportunities.domain.LocalSimulatedJdExtractor;
import com.ijca.modules.opportunities.domain.LocalSimulatedJdExtractor.ExtractedRequirement;
import com.ijca.modules.opportunities.domain.MatchResult;
import com.ijca.modules.opportunities.domain.MatchResultItem;
import com.ijca.modules.opportunities.infrastructure.JdExtractionJobRepository;
import com.ijca.modules.opportunities.infrastructure.JdRequirementDecisionRepository;
import com.ijca.modules.opportunities.infrastructure.JdRequirementRepository;
import com.ijca.modules.opportunities.infrastructure.JdVersionRepository;
import com.ijca.modules.opportunities.infrastructure.MatchResultItemRepository;
import com.ijca.modules.opportunities.infrastructure.MatchResultRepository;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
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
    private final CareerMatchEvidencePort careerMatchEvidencePort;
    private final JdContentPermissionPort jdContentPermissionPort;
    private final JdVersionRepository jdVersionRepository;
    private final JdRequirementRepository jdRequirementRepository;
    private final JdRequirementDecisionRepository jdRequirementDecisionRepository;
    private final JdExtractionJobRepository jdExtractionJobRepository;
    private final MatchResultRepository matchResultRepository;
    private final MatchResultItemRepository matchResultItemRepository;
    private final ObjectMapper objectMapper;

    public JobDescriptionService(
            IdentityAccountQuery identityAccountQuery,
            IdempotencyPort idempotencyPort,
            CareerTargetPersonalizationGate careerTargetPersonalizationGate,
            CareerMatchEvidencePort careerMatchEvidencePort,
            JdContentPermissionPort jdContentPermissionPort,
            JdVersionRepository jdVersionRepository,
            JdRequirementRepository jdRequirementRepository,
            JdRequirementDecisionRepository jdRequirementDecisionRepository,
            JdExtractionJobRepository jdExtractionJobRepository,
            MatchResultRepository matchResultRepository,
            MatchResultItemRepository matchResultItemRepository,
            ObjectMapper objectMapper
    ) {
        this.identityAccountQuery = identityAccountQuery;
        this.idempotencyPort = idempotencyPort;
        this.careerTargetPersonalizationGate = careerTargetPersonalizationGate;
        this.careerMatchEvidencePort = careerMatchEvidencePort;
        this.jdContentPermissionPort = jdContentPermissionPort;
        this.jdVersionRepository = jdVersionRepository;
        this.jdRequirementRepository = jdRequirementRepository;
        this.jdRequirementDecisionRepository = jdRequirementDecisionRepository;
        this.jdExtractionJobRepository = jdExtractionJobRepository;
        this.matchResultRepository = matchResultRepository;
        this.matchResultItemRepository = matchResultItemRepository;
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

    @Override
    @Transactional
    public CreateJdMatchResponse createJdMatch(
            UUID ownerId,
            UUID jdVersionId,
            CreateJdMatchRequest request,
            String idempotencyKey
    ) {
        // 1. Kiểm tra xác thực, khóa chống trùng và quyền nội dung TRƯỚC khi phát lại Idempotency-Key
        requireVerifiedActiveAccount(ownerId);
        String normalizedKey = IdempotencyHeaderSupport.requireValidKey(idempotencyKey);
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

        // 2. Kiểm tra schema API-026 chặt chẽ (profileVersionId, targetId, requirements 0–100, additionalProperties: false)
        ValidatedMatchRequest validated = validateMatchRequest(request);

        // 3. Kiểm tra chủ sở hữu của TẤT CẢ 3 ID nguồn TRƯỚC khi xử lý và phát lại (BR-004: khác chủ/không tồn tại -> 404)
        JdVersion jdVersion = jdVersionRepository.findByIdAndUserId(jdVersionId, ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "jd.not_found",
                        List.of("id"),
                        false
                ));

        ProfileMatchSnapshot profileSnapshot = careerMatchEvidencePort
                .findProfileVersionForOwner(ownerId, validated.profileVersionId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "profile.version.not_found",
                        List.of("profileVersionId"),
                        false
                ));

        CareerTargetSnapshot targetSnapshot = careerMatchEvidencePort
                .findTargetForOwner(ownerId, validated.targetId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "career.target.not_found",
                        List.of("targetId"),
                        false
                ));

        // 4. Chỉ cho đối chiếu trên phiên bản JD ĐÃ DUYỆT (loại bản nháp)
        if (jdVersion.getApprovedAt() == null) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "JD_VERSION_NOT_APPROVED",
                    "jd.match.draft_not_allowed",
                    List.of("id"),
                    false
            );
        }

        // 5. Đối chiếu chặt chẽ payload yêu cầu phía máy chủ với bộ yêu cầu đã duyệt của đúng jdVersionId
        //    Chặn thêm, bớt, trùng, đổi nhóm hoặc tráo dòng để nâng điểm; thiếu id chỉ ghép khi xác định duy nhất.
        List<JdRequirement> approvedRequirements = jdRequirementRepository
                .findAllByUserIdAndJdVersionIdOrderBySeqAsc(ownerId, jdVersion.getId());
        List<JdRequirement> reconciledRequirements = reconcileSubmittedRequirementsAgainstApproved(
                ownerId,
                jdVersion.getId(),
                approvedRequirements,
                validated.items()
        );

        // 6. Khóa bi quan hàng gốc JD để tuần tự hóa yêu cầu lưu đồng thời cùng khóa hoặc cùng JD
        jdVersionRepository.findByIdAndUserIdForUpdate(jdVersion.getRootId(), ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "jd.not_found",
                        List.of("id"),
                        false
                ));

        Instant now = Instant.now();
        String operation = "POST /api/v1/job-descriptions/" + jdVersionId + "/matches";
        String requestHash = buildMatchRequestHash(validated);

        // 7. Phát lại Idempotency-Key trong 24 giờ (trả cùng matchId) hoặc 409 IDEMPOTENCY_CONFLICT nếu khác nội dung
        Optional<StoredIdempotencyResponse> replayOpt = idempotencyPort.findReplayOrRejectConflict(
                ownerId,
                operation,
                normalizedKey,
                requestHash,
                now
        );
        if (replayOpt.isPresent()) {
            return deserializeJson(replayOpt.get().responseBodyJson(), CreateJdMatchResponse.class);
        }

        // 8. Chạy bộ máy đối chiếu theo bằng chứng (ánh xạ career.api -> record thuần domain tại tầng application)
        CandidateEvidenceInput candidateEvidence = toCandidateEvidenceInput(profileSnapshot, targetSnapshot);
        EvaluationSummary summary = JdEvidenceMatchingEngine.evaluate(
                reconciledRequirements,
                candidateEvidence,
                jdVersion.getFeedbackLang()
        );

        UUID matchId = UUID.randomUUID();
        MatchResult matchEntity = new MatchResult(
                matchId,
                ownerId,
                jdVersion.getId(),
                jdVersion.getRootId(),
                profileSnapshot.id(),
                targetSnapshot.id(),
                summary.ruleVersion(),
                summary.numerator(),
                summary.denominator(),
                summary.score(),
                now
        );
        matchResultRepository.saveAndFlush(matchEntity);

        List<MatchResultItem> itemEntities = new ArrayList<>(summary.items().size());
        int seqCounter = 1;
        for (EvaluatedRequirement eval : summary.items()) {
            itemEntities.add(new MatchResultItem(
                    UUID.randomUUID(),
                    ownerId,
                    matchId,
                    eval.jdRequirementId(),
                    seqCounter++,
                    eval.category(),
                    eval.weight(),
                    eval.criterion(),
                    eval.quote(),
                    eval.status(),
                    eval.fulfillment(),
                    eval.priorityRank(),
                    eval.reason(),
                    eval.matchedPart(),
                    eval.missingPart(),
                    eval.verificationQuestion(),
                    eval.preparationAction(),
                    serializeJson(eval.evidences()),
                    now
            ));
        }
        if (!itemEntities.isEmpty()) {
            matchResultItemRepository.saveAllAndFlush(itemEntities);
        }

        // 9. Kiểm tra trạng thái nguồn mới nhất (BR-033: nếu nguồn đã có phiên bản mới hơn -> báo cũ & yêu cầu chạy lại)
        int latestJdRev = jdVersionRepository.findMaxRevByRootIdAndUserId(jdVersion.getRootId(), ownerId);
        List<String> staleReasons = computeStaleReasons(jdVersion, latestJdRev, profileSnapshot, targetSnapshot);
        boolean stale = !staleReasons.isEmpty();

        CreateJdMatchResponse responseBody = buildMatchResponse(
                matchEntity,
                jdVersion.getRev(),
                profileSnapshot.rev(),
                targetSnapshot.rev(),
                itemEntities,
                stale,
                false,
                false,
                staleReasons,
                null,
                jdVersion.getFeedbackLang()
        );

        idempotencyPort.storeRecord(new IdempotencyStoreCommand(
                ownerId,
                operation,
                normalizedKey,
                requestHash,
                HttpStatus.CREATED.value(),
                null,
                serializeJson(responseBody),
                now
        ));

        return responseBody;
    }

    @Override
    @Transactional(readOnly = true)
    public CreateJdMatchResponse getMatchResultView(UUID ownerId, UUID matchId) {
        requireVerifiedActiveAccount(ownerId);
        if (matchId == null) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "RESOURCE_NOT_FOUND",
                    "jd.match.not_found",
                    List.of("matchId"),
                    false
            );
        }

        MatchResult match = matchResultRepository.findByIdAndUserId(matchId, ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "jd.match.not_found",
                        List.of("matchId"),
                        false
                ));

        Optional<JdVersion> jdOpt = jdVersionRepository.findByIdAndUserId(match.getJdVersionId(), ownerId);
        Optional<ProfileMatchSnapshot> profileOpt = careerMatchEvidencePort
                .findProfileVersionForOwner(ownerId, match.getProfileVersionId());
        Optional<CareerTargetSnapshot> targetOpt = careerMatchEvidencePort
                .findTargetForOwner(ownerId, match.getTargetId());

        if (jdOpt.isEmpty() || profileOpt.isEmpty() || targetOpt.isEmpty()) {
            // BR-033: Nguồn chính đã bị xóa -> ẩn toàn bộ nội dung phụ thuộc
            return new CreateJdMatchResponse(
                    match.getId(),
                    match.getJdVersionId(),
                    match.getJdRootId(),
                    jdOpt.map(JdVersion::getRev).orElse(0),
                    match.getProfileVersionId(),
                    profileOpt.map(ProfileMatchSnapshot::rev).orElse(0),
                    match.getTargetId(),
                    targetOpt.map(CareerTargetSnapshot::rev).orElse(0),
                    match.getRuleVersion(),
                    BigDecimal.ZERO,
                    BigDecimal.ZERO,
                    null,
                    true,
                    "jd.match.source_deleted_hidden",
                    true,
                    true,
                    true,
                    true,
                    List.of("SOURCE_DELETED"),
                    0,
                    0,
                    0,
                    0,
                    0,
                    List.of(),
                    match.getCreatedAt()
            );
        }

        JdVersion jdVersion = jdOpt.get();
        ProfileMatchSnapshot profileSnapshot = profileOpt.get();
        CareerTargetSnapshot targetSnapshot = targetOpt.get();

        int latestJdRev = jdVersionRepository.findMaxRevByRootIdAndUserId(jdVersion.getRootId(), ownerId);
        List<String> staleReasons = new ArrayList<>(computeStaleReasons(
                jdVersion,
                latestJdRev,
                profileSnapshot,
                targetSnapshot
        ));

        Set<UUID> existingProfileEvidenceIds = new HashSet<>();
        for (ProfileProjectItem p : profileSnapshot.projects()) {
            existingProfileEvidenceIds.add(p.id());
        }
        for (ProfileFactItem f : profileSnapshot.facts()) {
            existingProfileEvidenceIds.add(f.id());
        }

        List<MatchResultItem> storedItems = matchResultItemRepository
                .findAllByUserIdAndMatchResultIdOrderByPriorityRankAscSeqAsc(ownerId, match.getId());

        return buildMatchResponse(
                match,
                jdVersion.getRev(),
                profileSnapshot.rev(),
                targetSnapshot.rev(),
                storedItems,
                !staleReasons.isEmpty(),
                false,
                false,
                staleReasons,
                existingProfileEvidenceIds,
                jdVersion.getFeedbackLang()
        );
    }

    private ValidatedMatchRequest validateMatchRequest(CreateJdMatchRequest request) {
        if (request == null) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "jd.match.validation.failed",
                    List.of("profileVersionId", "targetId", "requirements"),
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

        List<String> missingFields = new ArrayList<>();
        if (request.profileVersionId() == null) {
            missingFields.add("profileVersionId");
        }
        if (request.targetId() == null) {
            missingFields.add("targetId");
        }
        if (request.requirements() == null || request.requirements().size() > MAX_APPROVED_REQUIREMENTS) {
            missingFields.add("requirements");
        }
        if (!missingFields.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "jd.match.validation.failed",
                    missingFields,
                    false
            );
        }

        // Tái sử dụng đúng quy tắc schema Requirement chặt chẽ của AUX-013 (additionalProperties: false, không trùng ID)
        List<ValidatedReviewItem> validatedItems = validateApproveRequest(
                new ApproveJdRequirementsRequest(request.requirements())
        );

        return new ValidatedMatchRequest(
                request.profileVersionId(),
                request.targetId(),
                validatedItems
        );
    }

    private List<JdRequirement> reconcileSubmittedRequirementsAgainstApproved(
            UUID ownerId,
            UUID jdVersionId,
            List<JdRequirement> approvedRequirements,
            List<ValidatedReviewItem> submittedItems
    ) {
        if (submittedItems.size() != approvedRequirements.size()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "MATCH_REQUIREMENTS_MISMATCH",
                    "jd.match.requirements_mismatch",
                    List.of("requirements"),
                    false
            );
        }

        Map<UUID, JdRequirement> approvedById = new HashMap<>();
        for (JdRequirement req : approvedRequirements) {
            approvedById.put(req.getId(), req);
        }

        Set<UUID> claimedIds = new LinkedHashSet<>();
        List<JdRequirement> orderedMatched = new ArrayList<>(submittedItems.size());

        // Bước 1: Ghép các dòng có id trước để loại trừ không bị ghép nhầm với dòng thiếu id
        List<Integer> noIdIndices = new ArrayList<>();
        Map<Integer, JdRequirement> resolvedByIndex = new HashMap<>();

        for (int i = 0; i < submittedItems.size(); i++) {
            ValidatedReviewItem sub = submittedItems.get(i);
            if (sub.sourceId() == null) {
                noIdIndices.add(i);
                continue;
            }
            JdRequirement approved = approvedById.get(sub.sourceId());
            if (approved == null) {
                if (jdRequirementRepository.findByIdAndUserId(sub.sourceId(), ownerId).isPresent()) {
                    // Thuộc cùng chủ nhưng ở phiên bản JD khác (ví dụ gửi nhầm sourceRequirementId bản cũ)
                    throw new ApiException(
                            HttpStatus.UNPROCESSABLE_ENTITY,
                            "REQUIREMENT_VERSION_MISMATCH",
                            "jd.requirement.version_mismatch",
                            List.of("requirements[" + i + "].id"),
                            false
                    );
                }
                // Thuộc chủ khác hoặc không tồn tại -> 404 theo BR-004
                throw new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "jd.requirement.not_found",
                        List.of("requirements[" + i + "].id"),
                        false
                );
            }
            if (!matchesApprovedExactly(approved, sub)) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "MATCH_REQUIREMENTS_TAMPERED",
                        "jd.match.requirements_tampered",
                        List.of("requirements[" + i + "]"),
                        false
                );
            }
            if (!claimedIds.add(approved.getId())) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "VALIDATION_FAILED",
                        "jd.requirement.duplicate_id",
                        List.of("requirements[" + i + "].id"),
                        false
                );
            }
            resolvedByIndex.put(i, approved);
        }

        // Bước 2: Với các dòng thiếu id, CHỈ ghép khi xác định DUY NHẤT trong phần còn lại
        for (int idx : noIdIndices) {
            ValidatedReviewItem sub = submittedItems.get(idx);
            List<JdRequirement> candidates = new ArrayList<>();
            for (JdRequirement approved : approvedRequirements) {
                if (!claimedIds.contains(approved.getId()) && matchesApprovedExactly(approved, sub)) {
                    candidates.add(approved);
                }
            }
            if (candidates.isEmpty()) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "MATCH_REQUIREMENTS_TAMPERED",
                        "jd.match.requirements_tampered",
                        List.of("requirements[" + idx + "]"),
                        false
                );
            }
            if (candidates.size() > 1) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "MATCH_REQUIREMENT_AMBIGUOUS",
                        "jd.match.requirement_ambiguous",
                        List.of("requirements[" + idx + "]"),
                        false
                );
            }
            JdRequirement uniqueMatch = candidates.get(0);
            claimedIds.add(uniqueMatch.getId());
            resolvedByIndex.put(idx, uniqueMatch);
        }

        if (claimedIds.size() != approvedRequirements.size()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "MATCH_REQUIREMENTS_MISMATCH",
                    "jd.match.requirements_mismatch",
                    List.of("requirements"),
                    false
            );
        }

        // Giữ nguyên thứ tự seq đã duyệt để đánh giá ổn định, mỗi yêu cầu đúng 1 lần
        for (JdRequirement approved : approvedRequirements) {
            orderedMatched.add(approved);
        }
        return orderedMatched;
    }

    private static boolean matchesApprovedExactly(JdRequirement approved, ValidatedReviewItem submitted) {
        String approvedQuote = approved.getQuote() != null ? approved.getQuote() : "";
        String submittedQuote = submitted.quote() != null ? submitted.quote() : "";
        return approved.getCategory() == submitted.category()
                && approved.getCriterion().trim().equals(submitted.text().trim())
                && approvedQuote.equals(submittedQuote);
    }

    private static List<String> computeStaleReasons(
            JdVersion jdVersion,
            int latestJdRev,
            ProfileMatchSnapshot profileSnapshot,
            CareerTargetSnapshot targetSnapshot
    ) {
        List<String> reasons = new ArrayList<>();
        if (jdVersion.getRev() < latestJdRev) {
            reasons.add("JD_VERSION_SUPERSEDED");
        }
        if (profileSnapshot.isSuperseded()) {
            reasons.add("PROFILE_VERSION_SUPERSEDED");
        }
        if (targetSnapshot.isSuperseded()) {
            reasons.add("TARGET_SUPERSEDED");
        }
        return reasons;
    }

    private CreateJdMatchResponse buildMatchResponse(
            MatchResult match,
            int jdRev,
            int profileRev,
            int targetRev,
            List<MatchResultItem> entities,
            boolean baseStale,
            boolean baseSourceDeleted,
            boolean baseHidden,
            List<String> initialStaleReasons,
            Set<UUID> existingProfileEvidenceIds,
            String feedbackLang
    ) {
        boolean ja = "ja".equalsIgnoreCase(feedbackLang);
        boolean sourceDeleted = baseSourceDeleted;
        List<String> staleReasons = new ArrayList<>(initialStaleReasons);

        int metCount = 0;
        int partialCount = 0;
        int needsVerificationCount = 0;
        int missingEvidenceCount = 0;
        int unclearCount = 0;

        List<MatchResultItemView> itemViews = new ArrayList<>(entities.size());
        for (MatchResultItem entity : entities) {
            List<EvidenceCitation> storedCitations = deserializeCitations(entity.getEvidencesJson());
            boolean itemHasDeletedEvidence = false;
            List<MatchEvidenceView> visibleEvidences = new ArrayList<>();

            for (EvidenceCitation c : storedCitations) {
                if (existingProfileEvidenceIds != null
                        && c.sourceId() != null
                        && !existingProfileEvidenceIds.contains(c.sourceId())) {
                    itemHasDeletedEvidence = true;
                    sourceDeleted = true;
                    continue;
                }
                visibleEvidences.add(new MatchEvidenceView(
                        c.sourceId(),
                        c.sourceType(),
                        c.field(),
                        c.label(),
                        c.locator(),
                        c.confirmed(),
                        c.status()
                ));
            }

            switch (entity.getMatchStatus()) {
                case MET -> metCount++;
                case PARTIAL -> partialCount++;
                case NEEDS_VERIFICATION -> needsVerificationCount++;
                case MISSING_EVIDENCE -> missingEvidenceCount++;
                case UNCLEAR -> unclearCount++;
            }

            String effectiveReason = itemHasDeletedEvidence
                    ? (ja
                            ? "参照していたプロフィール根拠が削除されたため、この項目の依存内容を非表示にしました。再照合してください。"
                            : "Dữ kiện bằng chứng nguồn đã bị xóa nên nội dung phụ thuộc của mục này đã được ẩn theo BR-033. Vui lòng đối chiếu lại.")
                    : entity.getReason();

            itemViews.add(new MatchResultItemView(
                    entity.getId(),
                    entity.getJdRequirementId(),
                    entity.getSeq(),
                    entity.getCategory().name(),
                    entity.getWeight(),
                    entity.getCriterion(),
                    entity.getQuote(),
                    entity.getMatchStatus().name(),
                    entity.getFulfillment(),
                    entity.getPriorityRank(),
                    effectiveReason,
                    itemHasDeletedEvidence ? null : entity.getMatchedPart(),
                    entity.getMissingPart(),
                    entity.getVerificationQuestion(),
                    entity.getPreparationAction(),
                    List.copyOf(visibleEvidences),
                    itemHasDeletedEvidence
            ));
        }

        if (sourceDeleted && !staleReasons.contains("EVIDENCE_SOURCE_DELETED")) {
            staleReasons.add("EVIDENCE_SOURCE_DELETED");
        }
        boolean stale = baseStale || sourceDeleted;
        boolean insufficientData = match.getScore() == null;
        String insufficientReason = null;
        if (insufficientData) {
            if (entities.isEmpty()) {
                insufficientReason = ja
                        ? "承認済み要件が0件のため、カバレッジを算出できません（N/A）。"
                        : "Chưa có yêu cầu nào được duyệt (0 mục) nên không thể tính tỷ lệ bao phủ (N/A).";
            } else {
                insufficientReason = ja
                        ? "明確な必須・歓迎要件がなく要確認項目のみのため、0%ではなくN/Aを表示します。確認質問に回答後に再照合してください。"
                        : "Không có yêu cầu bắt buộc hoặc ưu tiên rõ ràng (chỉ có mục chưa rõ) nên hiển thị N/A thay vì 0%. Hãy xác minh thêm rồi đối chiếu lại.";
            }
        }

        return new CreateJdMatchResponse(
                match.getId(),
                match.getJdVersionId(),
                match.getJdRootId(),
                jdRev,
                match.getProfileVersionId(),
                profileRev,
                match.getTargetId(),
                targetRev,
                match.getRuleVersion(),
                match.getNumerator(),
                match.getDenominator(),
                match.getScore(),
                insufficientData,
                insufficientReason,
                stale,
                sourceDeleted,
                baseHidden,
                stale,
                List.copyOf(staleReasons),
                metCount,
                partialCount,
                needsVerificationCount,
                missingEvidenceCount,
                unclearCount,
                List.copyOf(itemViews),
                match.getCreatedAt()
        );
    }

    private List<EvidenceCitation> deserializeCitations(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<EvidenceCitation>>() {
            });
        } catch (JsonProcessingException ex) {
            return List.of();
        }
    }

    private static CandidateEvidenceInput toCandidateEvidenceInput(
            ProfileMatchSnapshot profile,
            CareerTargetSnapshot target
    ) {
        List<ProjectEvidenceInput> projects = profile.projects().stream()
                .map(p -> new ProjectEvidenceInput(
                        p.id(),
                        p.projectKey(),
                        p.name(),
                        p.projectCategory(),
                        p.contribution(),
                        p.result(),
                        p.technologies(),
                        p.confirmed(),
                        p.locator()
                ))
                .toList();
        List<WorkEvidenceInput> works = profile.workExperiences().stream()
                .map(w -> new WorkEvidenceInput(
                        w.id(),
                        w.company(),
                        w.role(),
                        w.description(),
                        w.confirmed(),
                        w.locator()
                ))
                .toList();
        List<CertEvidenceInput> certs = profile.certifications().stream()
                .map(c -> new CertEvidenceInput(
                        c.id(),
                        c.name(),
                        c.level(),
                        c.status(),
                        c.confirmed(),
                        c.locator()
                ))
                .toList();
        List<FactEvidenceInput> facts = profile.facts().stream()
                .map(f -> new FactEvidenceInput(
                        f.id(),
                        f.field(),
                        f.factKey(),
                        f.value(),
                        f.sourceType(),
                        f.locator(),
                        f.confirmed()
                ))
                .toList();
        return new CandidateEvidenceInput(
                target != null ? target.japaneseLevel() : null,
                projects,
                works,
                certs,
                facts
        );
    }

    private static String buildMatchRequestHash(ValidatedMatchRequest req) {
        List<String> parts = new ArrayList<>(req.items().size() * 4 + 3);
        parts.add(req.profileVersionId().toString());
        parts.add(req.targetId().toString());
        parts.add(String.valueOf(req.items().size()));
        for (ValidatedReviewItem item : req.items()) {
            parts.add(item.sourceId() != null ? item.sourceId().toString() : "");
            parts.add(item.category().name());
            parts.add(item.text());
            parts.add(item.quote());
        }
        return IdempotencyHeaderSupport.sha256Canonical(parts.toArray(String[]::new));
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

    private record ValidatedMatchRequest(
            UUID profileVersionId,
            UUID targetId,
            List<ValidatedReviewItem> items
    ) {
    }
}
