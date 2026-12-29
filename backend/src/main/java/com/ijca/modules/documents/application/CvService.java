package com.ijca.modules.documents.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.api.CareerMatchEvidencePort;
import com.ijca.modules.career.api.ProfileMatchSnapshot;
import com.ijca.modules.documents.api.CatalogResponse;
import com.ijca.modules.documents.api.CatalogTemplateItemView;
import com.ijca.modules.documents.api.CreateCvRequest;
import com.ijca.modules.documents.api.CreateCvResponse;
import com.ijca.modules.documents.api.CvContentView;
import com.ijca.modules.documents.api.CvContentView.CertificationEntryView;
import com.ijca.modules.documents.api.CvContentView.FactEntryView;
import com.ijca.modules.documents.api.CvContentView.ProjectEntryView;
import com.ijca.modules.documents.api.CvContentView.WorkExperienceEntryView;
import com.ijca.modules.documents.api.CvListItemView;
import com.ijca.modules.documents.api.CvListResponse;
import com.ijca.modules.documents.api.CvUseCase;
import com.ijca.modules.documents.domain.Cv;
import com.ijca.modules.documents.domain.CvContentAssembler;
import com.ijca.modules.documents.domain.CvContentAssembler.AssembledCvContent;
import com.ijca.modules.documents.domain.CvContentAssembler.CertificationSource;
import com.ijca.modules.documents.domain.CvContentAssembler.FactSource;
import com.ijca.modules.documents.domain.CvContentAssembler.JdContextInput;
import com.ijca.modules.documents.domain.CvContentAssembler.ProfileSourceInput;
import com.ijca.modules.documents.domain.CvContentAssembler.ProjectSource;
import com.ijca.modules.documents.domain.CvContentAssembler.WorkExperienceSource;
import com.ijca.modules.documents.domain.CvTemplate;
import com.ijca.modules.documents.domain.CvTemplateStatus;
import com.ijca.modules.documents.domain.CvVersion;
import com.ijca.modules.documents.infrastructure.CvRepository;
import com.ijca.modules.documents.infrastructure.CvTemplateRepository;
import com.ijca.modules.documents.infrastructure.CvVersionRepository;
import com.ijca.modules.identity.api.AccountIdentityView;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdempotencyStoreCommand;
import com.ijca.modules.identity.api.IdentityAccountQuery;
import com.ijca.modules.identity.api.StoredIdempotencyResponse;
import com.ijca.modules.opportunities.api.JdVersionReadPort;
import com.ijca.modules.opportunities.api.JdVersionReadSnapshot;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application Service cho T010 (FR-CV-003, UC-008, API-019, AUX-009, AUX-026).
 *
 * Tuân thủ Modular Monolith:
 * - Chỉ giao tiếp với các module khác qua cổng công khai: IdentityAccountQuery, IdempotencyPort,
 *   CareerMatchEvidencePort và JdVersionReadPort.
 * - Mọi kiểm tra quyền sở hữu (profileVersionId, jdVersionId, parentId) trả 404 theo BR-004.
 * - Sao chép CV qua parentId luôn sinh cvId mới độc lập và chuỗi cv_version riêng, bảo toàn tuyệt đối CV gốc (TC-037, BR-008, BR-016).
 * - Không tự đổi mẫu khi mẫu DEPRECATED (trả 409 kèm mẫu thay thế) và không lưu CV khi ngôn ngữ không được mẫu hỗ trợ (422, TC-038).
 */
@Service
public class CvService implements CvUseCase {

    static final String OPERATION_POST_CVS = "POST /api/v1/cvs";
    static final int MAX_CV_NAME_CODE_POINTS = 100;
    static final int MAX_QUERY_CODE_POINTS = 100;
    static final int MAX_CURSOR_LENGTH = 4000;
    static final int DEFAULT_PAGE_SIZE = 20;
    private static final Set<String> ALLOWED_LANGUAGES = Set.of("vi", "ja");

    private final IdentityAccountQuery identityAccountQuery;
    private final IdempotencyPort idempotencyPort;
    private final CareerMatchEvidencePort careerMatchEvidencePort;
    private final JdVersionReadPort jdVersionReadPort;
    private final CvTemplateRepository cvTemplateRepository;
    private final CvRepository cvRepository;
    private final CvVersionRepository cvVersionRepository;
    private final ObjectMapper objectMapper;

    public CvService(
            IdentityAccountQuery identityAccountQuery,
            IdempotencyPort idempotencyPort,
            CareerMatchEvidencePort careerMatchEvidencePort,
            JdVersionReadPort jdVersionReadPort,
            CvTemplateRepository cvTemplateRepository,
            CvRepository cvRepository,
            CvVersionRepository cvVersionRepository,
            ObjectMapper objectMapper
    ) {
        this.identityAccountQuery = identityAccountQuery;
        this.idempotencyPort = idempotencyPort;
        this.careerMatchEvidencePort = careerMatchEvidencePort;
        this.jdVersionReadPort = jdVersionReadPort;
        this.cvTemplateRepository = cvTemplateRepository;
        this.cvRepository = cvRepository;
        this.cvVersionRepository = cvVersionRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public CreateCvResponse createCv(UUID ownerId, CreateCvRequest request, String idempotencyKey) {
        requireVerifiedActiveAccount(ownerId);

        String normalizedKey = IdempotencyHeaderSupport.requireValidKey(idempotencyKey);
        ValidatedCreateInput input = validateCreateRequest(request);

        // Kiểm tra chủ sở hữu của mọi ID trước khi xét idempotency replay (BR-004: trả 404, không lộ tồn tại tài khoản khác)
        ProfileMatchSnapshot profileSnapshot = careerMatchEvidencePort
                .findProfileVersionForOwner(ownerId, input.profileVersionId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "PROFILE_VERSION_NOT_FOUND",
                        "profile.version.not.found",
                        List.of("profileVersionId"),
                        false
                ));

        JdVersionReadSnapshot jdSnapshot = null;
        if (input.jdVersionId() != null) {
            jdSnapshot = jdVersionReadPort
                    .findJdVersionForOwner(ownerId, input.jdVersionId())
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.NOT_FOUND,
                            "JD_VERSION_NOT_FOUND",
                            "jd.version.not.found",
                            List.of("jdVersionId"),
                            false
                    ));
        }

        CvVersion parentVersion = null;
        if (input.parentId() != null) {
            parentVersion = cvVersionRepository
                    .findByIdAndUserId(input.parentId(), ownerId)
                    .orElseThrow(() -> new ApiException(
                            HttpStatus.NOT_FOUND,
                            "CV_VERSION_NOT_FOUND",
                            "cv.version.not.found",
                            List.of("parentId"),
                            false
                    ));
        }

        CvTemplate template = cvTemplateRepository
                .findById(input.templateId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "CV_TEMPLATE_NOT_FOUND",
                        "cv.template.not.found",
                        List.of("templateId"),
                        false
                ));

        // Mẫu ngừng phát hành: trả 409 kèm đề xuất mẫu thay thế, KHÔNG tự động đổi mẫu
        if (template.isDeprecated()) {
            List<String> fields = new ArrayList<>();
            fields.add("templateId");
            if (template.getReplacementTemplateId() != null) {
                fields.add("replacementTemplateId:" + template.getReplacementTemplateId());
                cvTemplateRepository.findById(template.getReplacementTemplateId())
                        .ifPresent(replacement -> fields.add("replacementTemplateCode:" + replacement.getCode()));
            }
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "TEMPLATE_DEPRECATED",
                    "cv.template.deprecated",
                    List.copyOf(fields),
                    false
            );
        }

        // TC-038: Mẫu không hỗ trợ ngôn ngữ đã chọn → 422, tuyệt đối không tạo hay lưu CV
        if (!template.supportsLanguage(input.taskLang())) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "TEMPLATE_LANGUAGE_UNSUPPORTED",
                    "cv.template.language.unsupported",
                    List.of("templateId", "taskLang"),
                    false
            );
        }

        Instant now = Instant.now();
        String requestHash = IdempotencyHeaderSupport.sha256Canonical(
                input.name(),
                input.profileVersionId().toString(),
                input.templateId().toString(),
                input.taskLang(),
                input.jdVersionId() != null ? input.jdVersionId().toString() : "",
                input.parentId() != null ? input.parentId().toString() : ""
        );

        Optional<StoredIdempotencyResponse> existing = idempotencyPort.findReplayOrRejectConflict(
                ownerId,
                OPERATION_POST_CVS,
                normalizedKey,
                requestHash,
                now
        );
        if (existing.isPresent()) {
            return deserializeCreateResponse(existing.get().responseBodyJson());
        }

        // Lắp ráp nội dung CV thuần miền: chỉ lấy dữ kiện có nguồn đã xác nhận (BR-007, TC-023, TC-024)
        AssembledCvContent assembled = CvContentAssembler.assemble(
                input.taskLang(),
                template.getCode(),
                toDomainProfileInput(profileSnapshot),
                jdSnapshot != null ? toDomainJdInput(jdSnapshot) : null
        );
        if (assembled.totalConfirmedEvidenceCount() == 0) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "PROFILE_NO_CONFIRMED_FACTS",
                    "cv.profile.no.confirmed.facts",
                    List.of("profileVersionId"),
                    false
            );
        }

        CvContentView contentView = toContentView(assembled);
        String contentJson = serializeJson(contentView);

        // Tạo thực thể CV mới độc lập (kể cả khi sao chép qua parentId -> sinh cvId riêng, bảo toàn CV gốc)
        Cv cv = new Cv(UUID.randomUUID(), ownerId, input.name(), now);
        cvRepository.saveAndFlush(cv);

        CvVersion version = new CvVersion(
                UUID.randomUUID(),
                ownerId,
                cv.getId(),
                1,
                parentVersion != null ? parentVersion.getId() : null,
                profileSnapshot.id(),
                jdSnapshot != null ? jdSnapshot.id() : null,
                template.getId(),
                input.taskLang(),
                contentJson,
                now
        );
        cvVersionRepository.saveAndFlush(version);

        cv.attachCurrentVersion(version.getId(), now);
        cvRepository.saveAndFlush(cv);

        CreateCvResponse response = new CreateCvResponse(
                cv.getId(),
                version.getId(),
                version.getRev(),
                cv.getName(),
                template.getId(),
                template.getCode(),
                template.getVersion(),
                version.getTaskLang(),
                version.getProfileVersionId(),
                profileSnapshot.rev(),
                version.getJdVersionId(),
                jdSnapshot != null ? jdSnapshot.rev() : null,
                version.getParentId(),
                parentVersion != null ? parentVersion.getCvId() : null,
                assembled.totalConfirmedEvidenceCount(),
                assembled.excludedUnconfirmedCount(),
                assembled.excludedPendingCertificationCount(),
                contentView,
                version.getCreatedAt()
        );

        idempotencyPort.storeRecord(new IdempotencyStoreCommand(
                ownerId,
                OPERATION_POST_CVS,
                normalizedKey,
                requestHash,
                HttpStatus.CREATED.value(),
                null,
                serializeJson(response),
                now
        ));

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public CvListResponse listCvs(UUID ownerId, String cursor, String query) {
        requireVerifiedActiveAccount(ownerId);

        String normalizedQuery = normalizeSearchQuery(query);
        DecodedCursor decodedCursor = decodeCursor(cursor);

        List<Cv> ownerCvs = cvRepository.findAllByUserIdAndArchivedAtIsNullOrderByUpdatedAtDescIdDesc(ownerId);
        List<Cv> filtered = new ArrayList<>();
        for (Cv cv : ownerCvs) {
            if (normalizedQuery != null) {
                String lowerName = cv.getName().toLowerCase(Locale.ROOT);
                if (!lowerName.contains(normalizedQuery)) {
                    continue;
                }
            }
            if (decodedCursor != null && !isStrictlyAfterCursor(cv, decodedCursor)) {
                continue;
            }
            filtered.add(cv);
        }

        boolean hasMore = filtered.size() > DEFAULT_PAGE_SIZE;
        List<Cv> page = hasMore ? filtered.subList(0, DEFAULT_PAGE_SIZE) : filtered;

        Map<UUID, CvTemplate> templatesById = new HashMap<>();
        for (CvTemplate tpl : cvTemplateRepository.findAllByOrderByCodeAsc()) {
            templatesById.put(tpl.getId(), tpl);
        }

        List<CvListItemView> items = new ArrayList<>(page.size());
        for (Cv cv : page) {
            if (cv.getCurrentVersionId() == null) {
                continue;
            }
            Optional<CvVersion> currentVersionOpt = cvVersionRepository.findByIdAndUserId(cv.getCurrentVersionId(), ownerId);
            if (currentVersionOpt.isEmpty()) {
                continue;
            }
            CvVersion ver = currentVersionOpt.get();
            CvTemplate tpl = templatesById.get(ver.getTemplateId());
            int confirmedCount = countConfirmedFactsFromJson(ver.getContentJson());
            items.add(new CvListItemView(
                    cv.getId(),
                    ver.getId(),
                    ver.getRev(),
                    cv.getName(),
                    ver.getTemplateId(),
                    tpl != null ? tpl.getCode() : "unknown",
                    ver.getTaskLang(),
                    ver.getProfileVersionId(),
                    ver.getJdVersionId(),
                    ver.getParentId(),
                    confirmedCount,
                    cv.getCreatedAt(),
                    cv.getUpdatedAt()
            ));
        }

        String nextCursor = null;
        if (hasMore && !page.isEmpty()) {
            Cv last = page.get(page.size() - 1);
            nextCursor = encodeCursor(last.getUpdatedAt(), last.getId());
        }

        return new CvListResponse(List.copyOf(items), nextCursor);
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogResponse getCatalog(UUID ownerId, String kind, String locale) {
        requireVerifiedActiveAccount(ownerId);

        List<String> invalidFields = new ArrayList<>();
        String normalizedKind = kind == null ? "" : kind.trim();
        if (normalizedKind.isEmpty() || normalizedKind.length() > 4000 || !"CV_TEMPLATE".equalsIgnoreCase(normalizedKind)) {
            invalidFields.add("kind");
        }
        String normalizedLocale = locale == null ? "" : locale.trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_LANGUAGES.contains(normalizedLocale)) {
            invalidFields.add("locale");
        }
        if (!invalidFields.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "catalog.query.invalid",
                    List.copyOf(invalidFields),
                    false
            );
        }

        boolean isJa = "ja".equals(normalizedLocale);
        List<CatalogTemplateItemView> items = cvTemplateRepository
                .findAllByStatusOrderByCodeAsc(CvTemplateStatus.PUBLISHED)
                .stream()
                .map(tpl -> new CatalogTemplateItemView(
                        tpl.getId(),
                        tpl.getCode(),
                        isJa ? tpl.getNameJa() : tpl.getNameVi(),
                        isJa ? tpl.getDescriptionJa() : tpl.getDescriptionVi(),
                        tpl.isSupportsVi(),
                        tpl.isSupportsJa(),
                        tpl.supportedLanguages(),
                        tpl.getStatus().name(),
                        tpl.getVersion(),
                        tpl.getReplacementTemplateId()
                ))
                .toList();

        return new CatalogResponse("CV_TEMPLATE", normalizedLocale, items);
    }

    private void requireVerifiedActiveAccount(UUID ownerId) {
        AccountIdentityView account = identityAccountQuery.findAccountIdentity(ownerId)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "UNAUTHORIZED",
                        "auth.required",
                        List.of(),
                        false
                ));
        if (!account.isVerifiedActive()) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "ACCOUNT_NOT_VERIFIED",
                    "account.verification.required",
                    List.of(),
                    false
            );
        }
    }

    private ValidatedCreateInput validateCreateRequest(CreateCvRequest request) {
        if (request == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "MALFORMED_REQUEST_BODY",
                    "request.body.malformed",
                    List.of(),
                    false
            );
        }
        if (!request.unknownFields().isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "request.unknown.fields",
                    List.copyOf(request.unknownFields().keySet()),
                    false
            );
        }

        List<String> invalidFields = new ArrayList<>();
        String trimmedName = request.name() == null ? "" : request.name().trim();
        int nameCodePoints = CvContentAssembler.countCodePoints(trimmedName);
        if (trimmedName.isEmpty() || nameCodePoints < 1 || nameCodePoints > MAX_CV_NAME_CODE_POINTS) {
            invalidFields.add("name");
        }
        if (request.profileVersionId() == null) {
            invalidFields.add("profileVersionId");
        }
        if (request.templateId() == null) {
            invalidFields.add("templateId");
        }
        String normalizedLang = request.taskLang() == null ? "" : request.taskLang().trim().toLowerCase(Locale.ROOT);
        if (!ALLOWED_LANGUAGES.contains(normalizedLang)) {
            invalidFields.add("taskLang");
        }

        if (!invalidFields.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "cv.create.validation.failed",
                    List.copyOf(invalidFields),
                    false
            );
        }

        return new ValidatedCreateInput(
                trimmedName,
                request.profileVersionId(),
                request.templateId(),
                normalizedLang,
                request.jdVersionId(),
                request.parentId()
        );
    }

    private String normalizeSearchQuery(String query) {
        if (query == null) {
            return null;
        }
        String trimmed = query.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (CvContentAssembler.countCodePoints(trimmed) > MAX_QUERY_CODE_POINTS) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "cv.list.query.too.long",
                    List.of("query"),
                    false
            );
        }
        return trimmed.toLowerCase(Locale.ROOT);
    }

    private DecodedCursor decodeCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return null;
        }
        if (cursor.length() > MAX_CURSOR_LENGTH) {
            throw invalidCursorException();
        }
        try {
            byte[] bytes = Base64.getUrlDecoder().decode(cursor.trim());
            String raw = new String(bytes, StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|", -1);
            if (parts.length != 2) {
                throw invalidCursorException();
            }
            Instant updatedAt = Instant.parse(parts[0]);
            UUID id = UUID.fromString(parts[1]);
            return new DecodedCursor(updatedAt, id);
        } catch (IllegalArgumentException | java.time.format.DateTimeParseException ex) {
            throw invalidCursorException();
        }
    }

    private String encodeCursor(Instant updatedAt, UUID id) {
        String raw = updatedAt.toString() + "|" + id.toString();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private boolean isStrictlyAfterCursor(Cv cv, DecodedCursor cursor) {
        int timeCompare = cv.getUpdatedAt().compareTo(cursor.updatedAt());
        if (timeCompare < 0) {
            return true;
        }
        if (timeCompare > 0) {
            return false;
        }
        return cv.getId().toString().compareTo(cursor.id().toString()) < 0;
    }

    private ApiException invalidCursorException() {
        return new ApiException(
                HttpStatus.BAD_REQUEST,
                "INVALID_CURSOR",
                "pagination.cursor.invalid",
                List.of("cursor"),
                false
        );
    }

    private ProfileSourceInput toDomainProfileInput(ProfileMatchSnapshot snapshot) {
        List<ProjectSource> projects = snapshot.projects().stream()
                .map(p -> new ProjectSource(
                        p.id(),
                        p.projectKey(),
                        p.name(),
                        p.projectCategory(),
                        p.teamSize(),
                        p.roleName(),
                        p.contribution(),
                        p.result(),
                        p.evidenceUrl(),
                        p.startDate(),
                        p.endDate(),
                        p.confirmed(),
                        p.locator()
                ))
                .toList();
        List<WorkExperienceSource> workExperiences = snapshot.workExperiences().stream()
                .map(w -> new WorkExperienceSource(
                        w.id(),
                        w.company(),
                        w.role(),
                        w.startDate(),
                        w.endDate(),
                        w.description(),
                        w.evidenceUrl(),
                        w.confirmed(),
                        w.locator()
                ))
                .toList();
        List<CertificationSource> certifications = snapshot.certifications().stream()
                .map(c -> new CertificationSource(
                        c.id(),
                        c.name(),
                        c.level(),
                        c.status(),
                        c.issuer(),
                        c.date(),
                        c.evidenceUrl(),
                        c.confirmed(),
                        c.locator()
                ))
                .toList();
        List<FactSource> facts = snapshot.facts().stream()
                .map(f -> new FactSource(
                        f.id(),
                        f.field(),
                        f.factKey(),
                        f.value(),
                        f.sourceType(),
                        f.locator(),
                        f.confirmed()
                ))
                .toList();
        return new ProfileSourceInput(
                snapshot.id(),
                snapshot.rev(),
                projects,
                workExperiences,
                certifications,
                facts
        );
    }

    private JdContextInput toDomainJdInput(JdVersionReadSnapshot jdSnapshot) {
        return new JdContextInput(
                jdSnapshot.id(),
                jdSnapshot.rev(),
                jdSnapshot.approved(),
                jdSnapshot.sourceUrl(),
                jdSnapshot.requirementSummaries()
        );
    }

    private CvContentView toContentView(AssembledCvContent assembled) {
        List<ProjectEntryView> projects = assembled.projects().stream()
                .map(p -> new ProjectEntryView(
                        p.sourceId(),
                        p.projectKey(),
                        p.name(),
                        p.projectCategory(),
                        p.teamSize(),
                        p.roleName(),
                        p.contribution(),
                        p.result(),
                        p.evidenceUrl(),
                        p.startDate(),
                        p.endDate(),
                        p.locator()
                ))
                .toList();
        List<WorkExperienceEntryView> workExperiences = assembled.workExperiences().stream()
                .map(w -> new WorkExperienceEntryView(
                        w.sourceId(),
                        w.company(),
                        w.role(),
                        w.startDate(),
                        w.endDate(),
                        w.description(),
                        w.evidenceUrl(),
                        w.locator()
                ))
                .toList();
        List<CertificationEntryView> certs = assembled.achievedCertifications().stream()
                .map(c -> new CertificationEntryView(
                        c.sourceId(),
                        c.name(),
                        c.level(),
                        c.status(),
                        c.issuer(),
                        c.date(),
                        c.evidenceUrl(),
                        c.locator()
                ))
                .toList();
        List<FactEntryView> facts = assembled.confirmedFacts().stream()
                .map(f -> new FactEntryView(
                        f.sourceId(),
                        f.field(),
                        f.factKey(),
                        f.value(),
                        f.sourceType(),
                        f.locator()
                ))
                .toList();
        return new CvContentView(
                assembled.schemaVersion(),
                assembled.taskLang(),
                assembled.templateCode(),
                assembled.profileVersionId(),
                assembled.profileRev(),
                assembled.jdVersionId(),
                assembled.jdRev(),
                assembled.jdRequirementSummaries(),
                projects,
                workExperiences,
                certs,
                facts
        );
    }

    private int countConfirmedFactsFromJson(String contentJson) {
        try {
            CvContentView view = objectMapper.readValue(contentJson, CvContentView.class);
            int p = view.projects() != null ? view.projects().size() : 0;
            int w = view.workExperiences() != null ? view.workExperiences().size() : 0;
            int c = view.achievedCertifications() != null ? view.achievedCertifications().size() : 0;
            int f = view.confirmedFacts() != null ? view.confirmedFacts().size() : 0;
            return p + w + c + f;
        } catch (JsonProcessingException ex) {
            return 0;
        }
    }

    private String serializeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot serialize CV payload", ex);
        }
    }

    private CreateCvResponse deserializeCreateResponse(String json) {
        try {
            return objectMapper.readValue(json, CreateCvResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Cannot deserialize stored CV idempotency response", ex);
        }
    }

    private record ValidatedCreateInput(
            String name,
            UUID profileVersionId,
            UUID templateId,
            String taskLang,
            UUID jdVersionId,
            UUID parentId
    ) {
    }

    private record DecodedCursor(Instant updatedAt, UUID id) {
    }
}
