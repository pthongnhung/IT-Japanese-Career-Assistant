package com.ijca.modules.career.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.api.ActiveCareerTargetView;
import com.ijca.modules.career.api.ProfileCertificationItem;
import com.ijca.modules.career.api.ProfileConfirmationItem;
import com.ijca.modules.career.api.ProfileContradictionItem;
import com.ijca.modules.career.api.ProfileFactItem;
import com.ijca.modules.career.api.ProfileProjectItem;
import com.ijca.modules.career.api.ProfileReadResult;
import com.ijca.modules.career.api.ProfileSectionInput;
import com.ijca.modules.career.api.ProfileStateResponse;
import com.ijca.modules.career.api.ProfileUpdateResponse;
import com.ijca.modules.career.api.ProfileUpdateResult;
import com.ijca.modules.career.api.ProfileUseCase;
import com.ijca.modules.career.api.ProfileVersionSummary;
import com.ijca.modules.career.api.ProfileWorkExperienceItem;
import com.ijca.modules.career.api.UpdateProfileRequest;
import com.ijca.modules.career.domain.CareerTarget;
import com.ijca.modules.career.domain.CertificationStatus;
import com.ijca.modules.career.domain.FactSourceType;
import com.ijca.modules.career.domain.ProfileFact;
import com.ijca.modules.career.domain.ProfileProject;
import com.ijca.modules.career.domain.ProfileSectionField;
import com.ijca.modules.career.domain.ProfileValidationRules;
import com.ijca.modules.career.domain.ProfileVersion;
import com.ijca.modules.career.domain.ProjectCategory;
import com.ijca.modules.career.infrastructure.CareerTargetRepository;
import com.ijca.modules.career.infrastructure.ProfileFactRepository;
import com.ijca.modules.career.infrastructure.ProfileProjectRepository;
import com.ijca.modules.career.infrastructure.ProfileVersionRepository;
import com.ijca.modules.identity.api.AccountIdentityView;
import com.ijca.modules.identity.api.IdempotencyPort;
import com.ijca.modules.identity.api.IdempotencyStoreCommand;
import com.ijca.modules.identity.api.IdentityAccountQuery;
import com.ijca.modules.identity.api.StoredIdempotencyResponse;
import com.ijca.shared.api.ApiException;
import com.ijca.shared.api.IdempotencyHeaderSupport;
import com.ijca.shared.api.VersionPrecondition;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Application Service cho FR-PRO-002 (UC-005, AUX-006 GET /api/v1/me/profile & API-012 PUT /api/v1/me/profile).
 *
 * Bảo đảm quy tắc nghiệp vụ:
 * - BR-004: Luôn xác minh chủ sở hữu từ ownerId và kiểm tra chéo ID không thuộc tài khoản khác.
 * - BR-007: Chỉ dữ kiện đã xác nhận mới là khẳng định cá nhân; không tự bịa thành tích/chứng chỉ.
 * - BR-008: Mỗi lần lưu tạo profile_version bất biến mới có parentId nối bản trước.
 * - BR-030: Kiểm soát phiên bản If-Match / If-None-Match: *, xung đột trả 412.
 * - BR-031: Công nghệ trong kho mã / dự án không tự biến thành kỹ năng cá nhân đã xác nhận.
 * - TC-023: Lưu dự án học tập/cá nhân/nhóm không bao giờ sinh bản ghi WORK_EXPERIENCE.
 * - TC-024: Chứng chỉ AWAITING_RESULT hoặc PLANNED không bao giờ xuất hiện trong achievedCertifications/achievedFacts.
 */
@Service
public class ProfileService implements ProfileUseCase {

    static final String OPERATION_PUT_PROFILE = "PUT /api/v1/me/profile";

    private final IdentityAccountQuery identityAccountQuery;
    private final IdempotencyPort idempotencyPort;
    private final CareerTargetRepository careerTargetRepository;
    private final ProfileVersionRepository profileVersionRepository;
    private final ProfileProjectRepository profileProjectRepository;
    private final ProfileFactRepository profileFactRepository;
    private final ObjectMapper objectMapper;

    public ProfileService(
            IdentityAccountQuery identityAccountQuery,
            IdempotencyPort idempotencyPort,
            CareerTargetRepository careerTargetRepository,
            ProfileVersionRepository profileVersionRepository,
            ProfileProjectRepository profileProjectRepository,
            ProfileFactRepository profileFactRepository,
            ObjectMapper objectMapper
    ) {
        this.identityAccountQuery = identityAccountQuery;
        this.idempotencyPort = idempotencyPort;
        this.careerTargetRepository = careerTargetRepository;
        this.profileVersionRepository = profileVersionRepository;
        this.profileProjectRepository = profileProjectRepository;
        this.profileFactRepository = profileFactRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public ProfileReadResult getCurrentProfile(UUID ownerId) {
        requireVerifiedActiveAccount(ownerId);

        ActiveCareerTargetView activeTarget = careerTargetRepository.findByUserIdAndActiveTrue(ownerId)
                .map(this::toActiveTargetView)
                .orElse(null);

        Optional<ProfileVersion> currentVersionOpt = profileVersionRepository.findByUserIdAndCurrentTrue(ownerId);
        if (currentVersionOpt.isEmpty()) {
            ProfileStateResponse emptyResponse = new ProfileStateResponse(
                    null,
                    0,
                    null,
                    null,
                    activeTarget,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of()
            );
            return new ProfileReadResult(emptyResponse, null);
        }

        ProfileVersion currentVersion = currentVersionOpt.get();
        List<ProfileProject> storedProjects = profileProjectRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(ownerId, currentVersion.getId());
        List<ProfileFact> storedFacts = profileFactRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(ownerId, currentVersion.getId());
        List<ProfileVersionSummary> versions = profileVersionRepository
                .findAllByUserIdOrderByRevDesc(ownerId)
                .stream()
                .map(v -> new ProfileVersionSummary(
                        v.getId(),
                        v.getRev(),
                        v.getParentId(),
                        v.getTargetId(),
                        v.isCurrent(),
                        v.getCreatedAt()
                ))
                .toList();

        Map<String, ProjectSnapshotMeta> projectMetaByKey = extractProjectSnapshotMeta(currentVersion.getSnapshot());

        List<ProfileProjectItem> projectItems = new ArrayList<>();
        List<ProfileFactItem> sections = new ArrayList<>();
        List<ProfileFactItem> achievedFacts = new ArrayList<>();
        List<ProfileConfirmationItem> itemsNeedingConfirmation = new ArrayList<>();

        for (ProfileProject project : storedProjects) {
            ProjectSnapshotMeta meta = projectMetaByKey.getOrDefault(
                    project.getProjectKey(),
                    ProjectSnapshotMeta.empty()
            );
            ProfileProjectItem item = new ProfileProjectItem(
                    project.getId(),
                    project.getProjectKey(),
                    project.getName(),
                    project.getProjectCategory() != null ? project.getProjectCategory().name() : null,
                    project.getTeamSize(),
                    project.getRoleName(),
                    project.getContribution(),
                    project.getResult(),
                    project.getEvidenceUrl(),
                    meta.startDate(),
                    meta.endDate(),
                    meta.technologies(),
                    project.isConfirmed(),
                    meta.locator()
            );
            projectItems.add(item);

            String serializedProjectValue = serializeProjectSectionValue(item);
            ProfileFactItem projectSectionFact = new ProfileFactItem(
                    project.getId(),
                    ProfileSectionField.PROJECT.name(),
                    project.getProjectKey(),
                    serializedProjectValue,
                    FactSourceType.PROJECT.name(),
                    meta.locator(),
                    project.isConfirmed()
            );
            sections.add(projectSectionFact);

            if (project.isConfirmed()) {
                achievedFacts.add(projectSectionFact);
            } else {
                itemsNeedingConfirmation.add(new ProfileConfirmationItem(
                        project.getId(),
                        ProfileSectionField.PROJECT.name(),
                        project.getProjectKey(),
                        project.getName(),
                        project.getEvidenceUrl() == null
                                ? "profile.confirm.project_missing_evidence"
                                : "profile.confirm.unconfirmed"
                ));
            }
        }

        List<ProfileWorkExperienceItem> workExperiences = new ArrayList<>();
        List<ProfileCertificationItem> certifications = new ArrayList<>();
        List<ProfileCertificationItem> achievedCertifications = new ArrayList<>();

        for (ProfileFact fact : storedFacts) {
            ProfileFactItem factItem = new ProfileFactItem(
                    fact.getId(),
                    fact.getField(),
                    fact.getFactKey(),
                    fact.getValue(),
                    fact.getSourceType().name(),
                    fact.getLocator(),
                    fact.isConfirmed()
            );
            sections.add(factItem);

            if (ProfileSectionField.WORK_EXPERIENCE.name().equals(fact.getField())) {
                workExperiences.add(parseStoredWorkExperience(fact));
                if (fact.isConfirmed()) {
                    achievedFacts.add(factItem);
                }
            } else if (ProfileSectionField.CERTIFICATION.name().equals(fact.getField())) {
                ProfileCertificationItem certItem = parseStoredCertification(fact);
                certifications.add(certItem);
                // TC-024 & BR-007: Chỉ chứng chỉ ACHIEVED và đã xác nhận mới thuộc dữ kiện đã đạt
                if (CertificationStatus.ACHIEVED.name().equals(certItem.status()) && fact.isConfirmed()) {
                    achievedCertifications.add(certItem);
                    achievedFacts.add(factItem);
                }
            } else if (fact.isConfirmed()) {
                achievedFacts.add(factItem);
            }

            if (!fact.isConfirmed()) {
                itemsNeedingConfirmation.add(new ProfileConfirmationItem(
                        fact.getId(),
                        fact.getField(),
                        fact.getFactKey(),
                        extractFactLabel(fact),
                        fact.getSourceType() == FactSourceType.GITHUB
                                ? "profile.confirm.github_skill_unverified"
                                : "profile.confirm.unconfirmed"
                ));
            }
        }

        List<ProfileContradictionItem> contradictions = detectContradictions(projectItems, certifications);

        ProfileStateResponse state = new ProfileStateResponse(
                currentVersion.getId(),
                currentVersion.getRev(),
                currentVersion.getParentId(),
                currentVersion.getCreatedAt(),
                activeTarget,
                List.copyOf(projectItems),
                List.copyOf(workExperiences),
                List.copyOf(certifications),
                List.copyOf(achievedCertifications),
                List.copyOf(achievedFacts),
                List.copyOf(sections),
                List.copyOf(itemsNeedingConfirmation),
                List.copyOf(contradictions),
                versions
        );
        return new ProfileReadResult(state, currentVersion.toEtag());
    }

    @Override
    @Transactional
    public ProfileUpdateResult upsertProfile(
            UUID ownerId,
            UpdateProfileRequest request,
            String idempotencyKey,
            String ifMatch,
            String ifNoneMatch
    ) {
        requireVerifiedActiveAccount(ownerId);

        String normalizedKey = IdempotencyHeaderSupport.requireValidKey(idempotencyKey);
        ValidatedProfile validated = validateAndNormalizeRequest(ownerId, request);
        VersionPrecondition precondition = VersionPrecondition.parse(
                ifMatch,
                ifNoneMatch,
                "profile.precondition.required",
                "profile.version.mismatch"
        );

        Instant now = Instant.now();
        String requestHash = IdempotencyHeaderSupport.sha256Canonical(validated.canonicalFingerprint());

        Optional<StoredIdempotencyResponse> replayedOpt = idempotencyPort.findReplayOrRejectConflict(
                ownerId,
                OPERATION_PUT_PROFILE,
                normalizedKey,
                requestHash,
                now
        );
        if (replayedOpt.isPresent()) {
            StoredIdempotencyResponse stored = replayedOpt.get();
            ProfileUpdateResponse cachedBody = deserializeUpdateResponse(stored.responseBodyJson());
            return new ProfileUpdateResult(cachedBody, stored.etag(), true);
        }

        UUID activeTargetId = careerTargetRepository.findByUserIdAndActiveTrue(ownerId)
                .map(CareerTarget::getId)
                .orElse(null);

        ProfileVersion savedVersion;
        if (precondition.createOnly()) {
            savedVersion = createFirstProfileVersion(ownerId, activeTargetId, validated, now);
        } else {
            savedVersion = createNextProfileVersion(ownerId, activeTargetId, validated, precondition.expectedRev(), now);
        }

        List<ProfileProjectItem> savedProjects = new ArrayList<>();
        List<ProfileCertificationItem> savedCertifications = new ArrayList<>();
        List<ProfileConfirmationItem> itemsNeedingConfirmation = new ArrayList<>();
        int workExperienceCount = 0;
        int achievedCertificationCount = 0;

        for (ValidatedProject vp : validated.projects()) {
            UUID rowId = UUID.randomUUID();
            ProfileProject entity = new ProfileProject(
                    rowId,
                    ownerId,
                    savedVersion.getId(),
                    vp.projectKey(),
                    vp.name(),
                    vp.projectCategory(),
                    vp.teamSize(),
                    vp.roleName(),
                    vp.contribution(),
                    vp.result(),
                    vp.evidenceUrl(),
                    vp.confirmed(),
                    now
            );
            profileProjectRepository.save(entity);

            ProfileProjectItem item = new ProfileProjectItem(
                    rowId,
                    vp.projectKey(),
                    vp.name(),
                    vp.projectCategory() != null ? vp.projectCategory().name() : null,
                    vp.teamSize(),
                    vp.roleName(),
                    vp.contribution(),
                    vp.result(),
                    vp.evidenceUrl(),
                    vp.startDate(),
                    vp.endDate(),
                    vp.technologies(),
                    vp.confirmed(),
                    vp.locator()
            );
            savedProjects.add(item);

            if (!vp.confirmed()) {
                itemsNeedingConfirmation.add(new ProfileConfirmationItem(
                        rowId,
                        ProfileSectionField.PROJECT.name(),
                        vp.projectKey(),
                        vp.name(),
                        vp.evidenceUrl() == null
                                ? "profile.confirm.project_missing_evidence"
                                : "profile.confirm.unconfirmed"
                ));
            }
        }

        for (ValidatedFact vf : validated.facts()) {
            UUID rowId = UUID.randomUUID();
            ProfileFact entity = new ProfileFact(
                    rowId,
                    ownerId,
                    savedVersion.getId(),
                    vf.field().name(),
                    vf.factKey(),
                    vf.jsonValue(),
                    vf.sourceType(),
                    null,
                    vf.locator(),
                    vf.confirmed(),
                    now
            );
            profileFactRepository.save(entity);

            if (vf.field() == ProfileSectionField.WORK_EXPERIENCE) {
                workExperienceCount++;
            } else if (vf.field() == ProfileSectionField.CERTIFICATION) {
                ProfileCertificationItem cert = parseStoredCertification(entity);
                savedCertifications.add(cert);
                if (CertificationStatus.ACHIEVED.name().equals(cert.status()) && vf.confirmed()) {
                    achievedCertificationCount++;
                }
            }

            if (!vf.confirmed()) {
                itemsNeedingConfirmation.add(new ProfileConfirmationItem(
                        rowId,
                        vf.field().name(),
                        vf.factKey(),
                        vf.label(),
                        vf.sourceType() == FactSourceType.GITHUB
                                ? "profile.confirm.github_skill_unverified"
                                : "profile.confirm.unconfirmed"
                ));
            }
        }

        profileProjectRepository.flush();
        profileFactRepository.flush();

        List<ProfileContradictionItem> contradictions = detectContradictions(savedProjects, savedCertifications);

        ProfileUpdateResponse responseBody = new ProfileUpdateResponse(
                savedVersion.getId(),
                savedVersion.getRev(),
                savedVersion.getParentId(),
                savedVersion.getTargetId(),
                List.copyOf(itemsNeedingConfirmation),
                List.copyOf(contradictions),
                savedProjects.size(),
                workExperienceCount,
                achievedCertificationCount
        );
        String etag = savedVersion.toEtag();

        idempotencyPort.storeRecord(new IdempotencyStoreCommand(
                ownerId,
                OPERATION_PUT_PROFILE,
                normalizedKey,
                requestHash,
                HttpStatus.OK.value(),
                etag,
                serializeUpdateResponse(responseBody),
                now
        ));

        return new ProfileUpdateResult(responseBody, etag, false);
    }

    private ProfileVersion createFirstProfileVersion(
            UUID ownerId,
            UUID activeTargetId,
            ValidatedProfile validated,
            Instant now
    ) {
        if (profileVersionRepository.existsByUserId(ownerId)) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "profile.already_exists",
                    List.of("If-None-Match"),
                    false
            );
        }

        ProfileVersion created = new ProfileVersion(
                UUID.randomUUID(),
                ownerId,
                1,
                activeTargetId,
                null,
                true,
                buildImmutableSnapshot(validated),
                now
        );
        try {
            return profileVersionRepository.saveAndFlush(created);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "profile.already_exists",
                    List.of("If-None-Match"),
                    false
            );
        }
    }

    private ProfileVersion createNextProfileVersion(
            UUID ownerId,
            UUID activeTargetId,
            ValidatedProfile validated,
            int expectedRev,
            Instant now
    ) {
        Optional<ProfileVersion> currentOpt = profileVersionRepository.findByUserIdAndCurrentTrue(ownerId);
        if (currentOpt.isEmpty() || currentOpt.get().getRev() != expectedRev) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "profile.version.mismatch",
                    List.of("If-Match"),
                    false
            );
        }
        UUID parentId = currentOpt.get().getId();

        int deactivatedRows = profileVersionRepository.deactivateCurrentIfRevisionMatches(ownerId, expectedRev);
        if (deactivatedRows == 0) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "profile.version.mismatch",
                    List.of("If-Match"),
                    false
            );
        }

        ProfileVersion nextVersion = new ProfileVersion(
                UUID.randomUUID(),
                ownerId,
                expectedRev + 1,
                activeTargetId,
                parentId,
                true,
                buildImmutableSnapshot(validated),
                now
        );
        try {
            return profileVersionRepository.saveAndFlush(nextVersion);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(
                    HttpStatus.PRECONDITION_FAILED,
                    "VERSION_CONFLICT",
                    "profile.version.mismatch",
                    List.of("If-Match"),
                    false
            );
        }
    }

    private ValidatedProfile validateAndNormalizeRequest(UUID ownerId, UpdateProfileRequest request) {
        if (request == null || request.sections() == null || request.confirmedIds() == null) {
            List<String> missing = new ArrayList<>();
            if (request == null || request.sections() == null) {
                missing.add("sections");
            }
            if (request == null || request.confirmedIds() == null) {
                missing.add("confirmedIds");
            }
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "profile.validation.failed",
                    missing,
                    false
            );
        }

        // BR-004 & OpenAPI additionalProperties: false — từ chối payload tự gán ownerId/userId hoặc trường ngoài schema
        if (!request.unknownFields().isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "profile.unknown_fields_not_allowed",
                    List.copyOf(request.unknownFields().keySet()),
                    false
            );
        }

        if (request.sections().size() > ProfileValidationRules.MAX_SECTIONS) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "profile.validation.failed",
                    List.of("sections"),
                    false
            );
        }
        if (request.confirmedIds().size() > ProfileValidationRules.MAX_CONFIRMED_IDS) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "profile.validation.failed",
                    List.of("confirmedIds"),
                    false
            );
        }

        Set<UUID> confirmedIdSet = new HashSet<>();
        for (int i = 0; i < request.confirmedIds().size(); i++) {
            UUID cid = request.confirmedIds().get(i);
            if (cid == null) {
                throw new ApiException(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "VALIDATION_FAILED",
                        "profile.validation.failed",
                        List.of("confirmedIds[" + i + "]"),
                        false
                );
            }
            verifyIdOwnership(ownerId, cid);
            confirmedIdSet.add(cid);
        }

        List<String> invalidFields = new ArrayList<>();
        Set<UUID> seenInputIds = new HashSet<>();
        Set<String> seenProjectKeys = new HashSet<>();
        Set<String> seenFactFieldKeys = new HashSet<>();
        List<ValidatedProject> projects = new ArrayList<>();
        List<ValidatedFact> facts = new ArrayList<>();
        List<String> fingerprintParts = new ArrayList<>();

        for (int i = 0; i < request.sections().size(); i++) {
            ProfileSectionInput input = request.sections().get(i);
            String prefix = "sections[" + i + "]";
            if (input == null) {
                invalidFields.add(prefix);
                continue;
            }
            if (!input.unknownFields().isEmpty()) {
                for (String unknownKey : input.unknownFields().keySet()) {
                    invalidFields.add(prefix + "." + unknownKey);
                }
                continue;
            }

            if (input.id() != null) {
                verifyIdOwnership(ownerId, input.id());
                if (!seenInputIds.add(input.id())) {
                    invalidFields.add(prefix + ".id");
                }
            }

            Optional<ProfileSectionField> fieldOpt = ProfileSectionField.fromRaw(input.field());
            if (fieldOpt.isEmpty()) {
                invalidFields.add(prefix + ".field");
                continue;
            }
            ProfileSectionField field = fieldOpt.get();

            if (input.value() == null || input.value().isBlank()) {
                invalidFields.add(prefix + ".value");
                continue;
            }

            String locator = input.locator() != null && !input.locator().isBlank()
                    ? input.locator().trim()
                    : "manual";
            if (locator.length() > ProfileValidationRules.MAX_LOCATOR_LENGTH) {
                invalidFields.add(prefix + ".locator");
                continue;
            }

            boolean inConfirmedIds = input.id() != null && confirmedIdSet.contains(input.id());
            if (Boolean.FALSE.equals(input.confirmed()) && inConfirmedIds) {
                invalidFields.add(prefix + ".confirmed");
                continue;
            }
            boolean confirmed = Boolean.TRUE.equals(input.confirmed()) || inConfirmedIds;

            if (field == ProfileSectionField.PROJECT) {
                ValidatedProject vp = parseAndValidateProject(input.value(), locator, confirmed, prefix, invalidFields);
                if (vp != null) {
                    if (!seenProjectKeys.add(vp.projectKey())) {
                        invalidFields.add(prefix + ".projectKey");
                    } else {
                        projects.add(vp);
                        fingerprintParts.add("PROJECT|" + vp.projectKey() + "|" + vp.name() + "|"
                                + (vp.projectCategory() != null ? vp.projectCategory().name() : "") + "|"
                                + vp.teamSize() + "|" + nullToEmpty(vp.roleName()) + "|" + vp.contribution() + "|"
                                + nullToEmpty(vp.result()) + "|" + nullToEmpty(vp.evidenceUrl()) + "|"
                                + nullToEmpty(vp.startDate()) + "|" + nullToEmpty(vp.endDate()) + "|"
                                + String.join(",", vp.technologies()) + "|" + vp.locator() + "|" + vp.confirmed());
                    }
                }
            } else {
                ValidatedFact vf = parseAndValidateFact(field, input.value(), locator, confirmed, i, prefix, invalidFields);
                if (vf != null) {
                    String uniqueKey = vf.field().name() + "::" + vf.factKey();
                    if (!seenFactFieldKeys.add(uniqueKey)) {
                        invalidFields.add(prefix + ".factKey");
                    } else {
                        facts.add(vf);
                        fingerprintParts.add(vf.field().name() + "|" + vf.factKey() + "|"
                                + vf.jsonValue() + "|" + vf.sourceType().name() + "|"
                                + vf.locator() + "|" + vf.confirmed());
                    }
                }
            }
        }

        // BR-004: Mọi UUID trong confirmedIds không khớp mục nào trong sections
        // (bao gồm ID không tồn tại lẫn ID đã bị chặn ở bước verifyIdOwnership) trả cùng 404 RESOURCE_NOT_FOUND
        // để không tạo kênh phân biệt sự tồn tại tài nguyên của tài khoản khác.
        for (UUID cid : confirmedIdSet) {
            if (!seenInputIds.contains(cid)) {
                throw new ApiException(
                        HttpStatus.NOT_FOUND,
                        "RESOURCE_NOT_FOUND",
                        "profile.resource.not_found",
                        List.of("id"),
                        false
                );
            }
        }

        if (!invalidFields.isEmpty()) {
            throw new ApiException(
                    HttpStatus.UNPROCESSABLE_ENTITY,
                    "VALIDATION_FAILED",
                    "profile.validation.failed",
                    invalidFields.stream().distinct().toList(),
                    false
            );
        }

        String canonicalFingerprint = String.join("\n", fingerprintParts);
        return new ValidatedProfile(List.copyOf(projects), List.copyOf(facts), canonicalFingerprint);
    }

    private ValidatedProject parseAndValidateProject(
            String rawValue,
            String locator,
            boolean confirmed,
            String prefix,
            List<String> invalidFields
    ) {
        JsonNode node = parseJsonObjectOrNull(rawValue);
        if (node == null) {
            invalidFields.add(prefix + ".value");
            return null;
        }

        String name = readTrimmedText(node, "name");
        String contribution = readTrimmedText(node, "contribution");
        String explicitKey = readTrimmedText(node, "projectKey");
        String rawCategory = readTrimmedText(node, "projectCategory");
        String roleName = readTrimmedText(node, "roleName");
        String result = readTrimmedText(node, "result");
        String evidenceUrl = readTrimmedText(node, "evidenceUrl");
        String startDate = readTrimmedText(node, "startDate");
        String endDate = readTrimmedText(node, "endDate");

        boolean valid = true;
        if (name == null || name.length() > ProfileValidationRules.MAX_PROJECT_NAME_LENGTH) {
            invalidFields.add(prefix + ".name");
            valid = false;
        }
        if (contribution == null || contribution.length() > ProfileValidationRules.MAX_CONTRIBUTION_LENGTH) {
            invalidFields.add(prefix + ".contribution");
            valid = false;
        }

        ProjectCategory category = null;
        if (rawCategory != null) {
            Optional<ProjectCategory> catOpt = ProfileValidationRules.parseProjectCategory(rawCategory);
            if (catOpt.isEmpty()) {
                invalidFields.add(prefix + ".projectCategory");
                valid = false;
            } else {
                category = catOpt.get();
            }
        }

        int teamSize = 1;
        if (node.has("teamSize") && !node.get("teamSize").isNull()) {
            if (!node.get("teamSize").isIntegralNumber()) {
                invalidFields.add(prefix + ".teamSize");
                valid = false;
            } else {
                teamSize = node.get("teamSize").asInt();
                if (teamSize < 1 || teamSize > ProfileValidationRules.MAX_TEAM_SIZE) {
                    invalidFields.add(prefix + ".teamSize");
                    valid = false;
                }
            }
        }

        if (roleName != null && roleName.length() > ProfileValidationRules.MAX_ROLE_NAME_LENGTH) {
            invalidFields.add(prefix + ".roleName");
            valid = false;
        }
        if (result != null && result.length() > ProfileValidationRules.MAX_RESULT_LENGTH) {
            invalidFields.add(prefix + ".result");
            valid = false;
        }
        if (evidenceUrl != null && !ProfileValidationRules.isValidHttpsUrl(evidenceUrl)) {
            invalidFields.add(prefix + ".evidenceUrl");
            valid = false;
        }

        if (!ProfileValidationRules.isValidDateRange(startDate, endDate)) {
            if (startDate != null && ProfileValidationRules.parseLocalDate(startDate, false).isEmpty()) {
                invalidFields.add(prefix + ".startDate");
            }
            if (endDate != null) {
                invalidFields.add(prefix + ".endDate");
            }
            valid = false;
        }

        List<String> technologies = new ArrayList<>();
        if (node.has("technologies") && !node.get("technologies").isNull()) {
            JsonNode techNode = node.get("technologies");
            if (!techNode.isArray() || techNode.size() > 30) {
                invalidFields.add(prefix + ".technologies");
                valid = false;
            } else {
                for (JsonNode item : techNode) {
                    if (item.isTextual() && !item.asText().isBlank()) {
                        technologies.add(item.asText().trim());
                    }
                }
            }
        }

        if (!valid) {
            return null;
        }

        String projectKey = ProfileValidationRules.normalizeKey(explicitKey, name, "prj");
        return new ValidatedProject(
                projectKey,
                name,
                category,
                teamSize,
                roleName,
                contribution,
                result,
                evidenceUrl,
                startDate,
                endDate,
                List.copyOf(technologies),
                locator,
                confirmed
        );
    }

    private ValidatedFact parseAndValidateFact(
            ProfileSectionField field,
            String rawValue,
            String locator,
            boolean confirmed,
            int index,
            String prefix,
            List<String> invalidFields
    ) {
        FactSourceType sourceType = inferSourceType(locator);

        return switch (field) {
            case CERTIFICATION -> parseCertificationFact(rawValue, locator, sourceType, confirmed, index, prefix, invalidFields);
            case WORK_EXPERIENCE -> parseWorkExperienceFact(rawValue, locator, sourceType, confirmed, index, prefix, invalidFields);
            case EDUCATION -> parseEducationFact(rawValue, locator, sourceType, confirmed, index, prefix, invalidFields);
            case GITHUB, PORTFOLIO -> parseLinkFact(field, rawValue, locator, sourceType, confirmed, index, prefix, invalidFields);
            default -> parseGeneralFact(field, rawValue, locator, sourceType, confirmed, index, prefix, invalidFields);
        };
    }

    private ValidatedFact parseCertificationFact(
            String rawValue,
            String locator,
            FactSourceType sourceType,
            boolean confirmed,
            int index,
            String prefix,
            List<String> invalidFields
    ) {
        JsonNode node = parseJsonObjectOrNull(rawValue);
        if (node == null) {
            invalidFields.add(prefix + ".value");
            return null;
        }

        String name = readTrimmedText(node, "name");
        String level = readTrimmedText(node, "level");
        String rawStatus = readTrimmedText(node, "status");
        String issuer = readTrimmedText(node, "issuer");
        String date = readTrimmedText(node, "date");
        String evidenceUrl = readTrimmedText(node, "evidenceUrl");
        String explicitKey = readTrimmedText(node, "factKey");

        boolean valid = true;
        if (name == null || name.length() > 200) {
            invalidFields.add(prefix + ".name");
            valid = false;
        }
        Optional<CertificationStatus> statusOpt = CertificationStatus.fromRaw(rawStatus);
        if (statusOpt.isEmpty()) {
            invalidFields.add(prefix + ".status");
            valid = false;
        }
        if (date != null && ProfileValidationRules.parseLocalDate(date, false).isEmpty()) {
            invalidFields.add(prefix + ".date");
            valid = false;
        }
        if (evidenceUrl != null && !ProfileValidationRules.isValidHttpsUrl(evidenceUrl)) {
            invalidFields.add(prefix + ".evidenceUrl");
            valid = false;
        }
        if (!valid) {
            return null;
        }

        CertificationStatus status = statusOpt.get();
        Map<String, Object> normalized = new LinkedHashMap<>();
        normalized.put("name", name);
        normalized.put("level", level);
        normalized.put("status", status.name());
        normalized.put("issuer", issuer);
        normalized.put("date", date);
        normalized.put("evidenceUrl", evidenceUrl);

        String seed = name + (level != null ? "-" + level : "") + "-" + status.name().toLowerCase(Locale.ROOT);
        String factKey = ProfileValidationRules.normalizeKey(explicitKey, seed, "cert-" + index);
        String label = level != null ? name + " " + level : name;
        return new ValidatedFact(
                ProfileSectionField.CERTIFICATION,
                factKey,
                writeJson(normalized),
                sourceType,
                locator,
                confirmed,
                label
        );
    }

    private ValidatedFact parseWorkExperienceFact(
            String rawValue,
            String locator,
            FactSourceType sourceType,
            boolean confirmed,
            int index,
            String prefix,
            List<String> invalidFields
    ) {
        JsonNode node = parseJsonObjectOrNull(rawValue);
        if (node == null) {
            invalidFields.add(prefix + ".value");
            return null;
        }

        String company = readTrimmedText(node, "company");
        String role = readTrimmedText(node, "role");
        String startDate = readTrimmedText(node, "startDate");
        String endDate = readTrimmedText(node, "endDate");
        String description = readTrimmedText(node, "description");
        String evidenceUrl = readTrimmedText(node, "evidenceUrl");
        String explicitKey = readTrimmedText(node, "factKey");

        boolean valid = true;
        if (company == null || company.length() > 200) {
            invalidFields.add(prefix + ".company");
            valid = false;
        }
        if (role == null || role.length() > 120) {
            invalidFields.add(prefix + ".role");
            valid = false;
        }
        if (description != null && description.length() > 2000) {
            invalidFields.add(prefix + ".description");
            valid = false;
        }
        if (!ProfileValidationRules.isValidDateRange(startDate, endDate)) {
            if (startDate != null && ProfileValidationRules.parseLocalDate(startDate, false).isEmpty()) {
                invalidFields.add(prefix + ".startDate");
            }
            if (endDate != null) {
                invalidFields.add(prefix + ".endDate");
            }
            valid = false;
        }
        if (evidenceUrl != null && !ProfileValidationRules.isValidHttpsUrl(evidenceUrl)) {
            invalidFields.add(prefix + ".evidenceUrl");
            valid = false;
        }
        if (!valid) {
            return null;
        }

        Map<String, Object> normalized = new LinkedHashMap<>();
        normalized.put("company", company);
        normalized.put("role", role);
        normalized.put("startDate", startDate);
        normalized.put("endDate", endDate);
        normalized.put("description", description);
        normalized.put("evidenceUrl", evidenceUrl);

        String factKey = ProfileValidationRules.normalizeKey(explicitKey, company + "-" + role, "work-" + index);
        return new ValidatedFact(
                ProfileSectionField.WORK_EXPERIENCE,
                factKey,
                writeJson(normalized),
                sourceType,
                locator,
                confirmed,
                company + " · " + role
        );
    }

    private ValidatedFact parseEducationFact(
            String rawValue,
            String locator,
            FactSourceType sourceType,
            boolean confirmed,
            int index,
            String prefix,
            List<String> invalidFields
    ) {
        JsonNode node = parseJsonObjectOrNull(rawValue);
        if (node == null) {
            invalidFields.add(prefix + ".value");
            return null;
        }

        String school = readTrimmedText(node, "school");
        String major = readTrimmedText(node, "major");
        String degree = readTrimmedText(node, "degree");
        String startDate = readTrimmedText(node, "startDate");
        String endDate = readTrimmedText(node, "endDate");
        String evidenceUrl = readTrimmedText(node, "evidenceUrl");
        String explicitKey = readTrimmedText(node, "factKey");

        boolean valid = true;
        if (school == null || school.length() > 200) {
            invalidFields.add(prefix + ".school");
            valid = false;
        }
        if (!ProfileValidationRules.isValidDateRange(startDate, endDate)) {
            if (startDate != null && ProfileValidationRules.parseLocalDate(startDate, false).isEmpty()) {
                invalidFields.add(prefix + ".startDate");
            }
            if (endDate != null) {
                invalidFields.add(prefix + ".endDate");
            }
            valid = false;
        }
        if (evidenceUrl != null && !ProfileValidationRules.isValidHttpsUrl(evidenceUrl)) {
            invalidFields.add(prefix + ".evidenceUrl");
            valid = false;
        }
        if (!valid) {
            return null;
        }

        Map<String, Object> normalized = new LinkedHashMap<>();
        normalized.put("school", school);
        normalized.put("major", major);
        normalized.put("degree", degree);
        normalized.put("startDate", startDate);
        normalized.put("endDate", endDate);
        normalized.put("evidenceUrl", evidenceUrl);

        String factKey = ProfileValidationRules.normalizeKey(explicitKey, school + (major != null ? "-" + major : ""), "edu-" + index);
        return new ValidatedFact(
                ProfileSectionField.EDUCATION,
                factKey,
                writeJson(normalized),
                sourceType,
                locator,
                confirmed,
                school
        );
    }

    private ValidatedFact parseLinkFact(
            ProfileSectionField field,
            String rawValue,
            String locator,
            FactSourceType sourceType,
            boolean confirmed,
            int index,
            String prefix,
            List<String> invalidFields
    ) {
        JsonNode node = parseJsonObjectOrNull(rawValue);
        String url;
        String label;
        String explicitKey = null;
        if (node != null) {
            url = readTrimmedText(node, "url");
            label = readTrimmedText(node, "label");
            explicitKey = readTrimmedText(node, "factKey");
        } else {
            url = rawValue.trim();
            label = field.name();
        }

        if (!ProfileValidationRules.isValidHttpsUrl(url)) {
            invalidFields.add(prefix + ".url");
            return null;
        }

        Map<String, Object> normalized = new LinkedHashMap<>();
        normalized.put("url", url);
        if (label != null) {
            normalized.put("label", label);
        }

        String factKey = ProfileValidationRules.normalizeKey(explicitKey, url, field.name().toLowerCase(Locale.ROOT) + "-" + index);
        return new ValidatedFact(
                field,
                factKey,
                writeJson(normalized),
                sourceType,
                locator,
                confirmed,
                label != null ? label : url
        );
    }

    private ValidatedFact parseGeneralFact(
            ProfileSectionField field,
            String rawValue,
            String locator,
            FactSourceType sourceType,
            boolean confirmed,
            int index,
            String prefix,
            List<String> invalidFields
    ) {
        String trimmed = rawValue.trim();
        if (trimmed.length() > 2000) {
            invalidFields.add(prefix + ".value");
            return null;
        }

        JsonNode node = parseJsonObjectOrNull(trimmed);
        String explicitKey = node != null ? readTrimmedText(node, "factKey") : null;
        String label = node != null
                ? Optional.ofNullable(readTrimmedText(node, "name"))
                        .or(() -> Optional.ofNullable(readTrimmedText(node, "text")))
                        .orElse(field.name())
                : trimmed;

        if (node != null) {
            String url = readTrimmedText(node, "evidenceUrl");
            if (url != null && !ProfileValidationRules.isValidHttpsUrl(url)) {
                invalidFields.add(prefix + ".evidenceUrl");
                return null;
            }
        }

        String jsonValue;
        if (node != null) {
            jsonValue = writeJson(node);
        } else {
            Map<String, Object> wrapped = new LinkedHashMap<>();
            wrapped.put("text", trimmed);
            jsonValue = writeJson(wrapped);
        }

        String factKey = ProfileValidationRules.normalizeKey(
                explicitKey,
                label,
                field.name().toLowerCase(Locale.ROOT) + "-" + index
        );
        return new ValidatedFact(field, factKey, jsonValue, sourceType, locator, confirmed, label);
    }

    private List<ProfileContradictionItem> detectContradictions(
            List<ProfileProjectItem> projects,
            List<ProfileCertificationItem> certifications
    ) {
        List<ProfileContradictionItem> result = new ArrayList<>();

        for (ProfileProjectItem p : projects) {
            if ("PERSONAL".equals(p.projectCategory()) && p.teamSize() > 1) {
                result.add(new ProfileContradictionItem(
                        p.id(),
                        ProfileSectionField.PROJECT.name(),
                        "PERSONAL_PROJECT_TEAM_SIZE_MISMATCH",
                        "profile.contradiction.personal_team_size"
                ));
            }
            if ("TEAM".equals(p.projectCategory()) && p.teamSize() == 1) {
                result.add(new ProfileContradictionItem(
                        p.id(),
                        ProfileSectionField.PROJECT.name(),
                        "TEAM_PROJECT_SIZE_ONE",
                        "profile.contradiction.team_size_one"
                ));
            }
            if (p.teamSize() > 1 && (p.roleName() == null || p.roleName().isBlank())) {
                result.add(new ProfileContradictionItem(
                        p.id(),
                        ProfileSectionField.PROJECT.name(),
                        "TEAM_ROLE_MISSING",
                        "profile.contradiction.team_role_missing"
                ));
            }
        }

        Map<String, Set<String>> certStatusesByIdentity = new HashMap<>();
        Map<String, UUID> firstCertIdByIdentity = new HashMap<>();
        for (ProfileCertificationItem cert : certifications) {
            String identity = (cert.name() + "::" + nullToEmpty(cert.level())).toLowerCase(Locale.ROOT);
            certStatusesByIdentity.computeIfAbsent(identity, k -> new HashSet<>()).add(cert.status());
            firstCertIdByIdentity.putIfAbsent(identity, cert.id());
        }
        for (Map.Entry<String, Set<String>> entry : certStatusesByIdentity.entrySet()) {
            Set<String> statuses = entry.getValue();
            if (statuses.contains(CertificationStatus.ACHIEVED.name()) && statuses.size() > 1) {
                result.add(new ProfileContradictionItem(
                        firstCertIdByIdentity.get(entry.getKey()),
                        ProfileSectionField.CERTIFICATION.name(),
                        "CERTIFICATION_STATUS_CONFLICT",
                        "profile.contradiction.certification_status_conflict"
                ));
            }
        }

        return result;
    }

    /**
     * BR-004: ID thuộc tài khoản khác trả 404 (cùng mã/message với ID không tồn tại) để không tiết lộ chủ sở hữu khác.
     */
    private void verifyIdOwnership(UUID ownerId, UUID candidateId) {
        if (profileProjectRepository.existsByIdAndUserIdNot(candidateId, ownerId)
                || profileFactRepository.existsByIdAndUserIdNot(candidateId, ownerId)) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "RESOURCE_NOT_FOUND",
                    "profile.resource.not_found",
                    List.of("id"),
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

    private String buildImmutableSnapshot(ValidatedProfile validated) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", 1);

        List<Map<String, Object>> projectSnapshots = new ArrayList<>();
        for (ValidatedProject vp : validated.projects()) {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("projectKey", vp.projectKey());
            p.put("name", vp.name());
            p.put("projectCategory", vp.projectCategory() != null ? vp.projectCategory().name() : null);
            p.put("teamSize", vp.teamSize());
            p.put("roleName", vp.roleName());
            p.put("contribution", vp.contribution());
            p.put("result", vp.result());
            p.put("evidenceUrl", vp.evidenceUrl());
            p.put("startDate", vp.startDate());
            p.put("endDate", vp.endDate());
            p.put("technologies", vp.technologies());
            p.put("locator", vp.locator());
            p.put("confirmed", vp.confirmed());
            projectSnapshots.add(p);
        }
        root.put("projects", projectSnapshots);

        List<Map<String, Object>> factSnapshots = new ArrayList<>();
        for (ValidatedFact vf : validated.facts()) {
            Map<String, Object> f = new LinkedHashMap<>();
            f.put("field", vf.field().name());
            f.put("factKey", vf.factKey());
            f.put("sourceType", vf.sourceType().name());
            f.put("locator", vf.locator());
            f.put("confirmed", vf.confirmed());
            factSnapshots.add(f);
        }
        root.put("facts", factSnapshots);

        return writeJson(root);
    }

    private Map<String, ProjectSnapshotMeta> extractProjectSnapshotMeta(String snapshotJson) {
        Map<String, ProjectSnapshotMeta> metaMap = new HashMap<>();
        JsonNode root = parseJsonObjectOrNull(snapshotJson);
        if (root == null || !root.has("projects") || !root.get("projects").isArray()) {
            return metaMap;
        }
        for (JsonNode p : root.get("projects")) {
            String key = readTrimmedText(p, "projectKey");
            if (key == null) {
                continue;
            }
            String startDate = readTrimmedText(p, "startDate");
            String endDate = readTrimmedText(p, "endDate");
            String locator = Optional.ofNullable(readTrimmedText(p, "locator")).orElse("manual");
            List<String> technologies = new ArrayList<>();
            if (p.has("technologies") && p.get("technologies").isArray()) {
                for (JsonNode tech : p.get("technologies")) {
                    if (tech.isTextual() && !tech.asText().isBlank()) {
                        technologies.add(tech.asText().trim());
                    }
                }
            }
            metaMap.put(key, new ProjectSnapshotMeta(startDate, endDate, List.copyOf(technologies), locator));
        }
        return metaMap;
    }

    private ProfileCertificationItem parseStoredCertification(ProfileFact fact) {
        JsonNode node = parseJsonObjectOrNull(fact.getValue());
        String name = node != null ? Optional.ofNullable(readTrimmedText(node, "name")).orElse(fact.getFactKey()) : fact.getFactKey();
        String level = node != null ? readTrimmedText(node, "level") : null;
        String status = node != null ? Optional.ofNullable(readTrimmedText(node, "status")).orElse(CertificationStatus.PLANNED.name()) : CertificationStatus.PLANNED.name();
        String issuer = node != null ? readTrimmedText(node, "issuer") : null;
        String date = node != null ? readTrimmedText(node, "date") : null;
        String evidenceUrl = node != null ? readTrimmedText(node, "evidenceUrl") : null;
        return new ProfileCertificationItem(
                fact.getId(),
                fact.getFactKey(),
                name,
                level,
                status,
                issuer,
                date,
                evidenceUrl,
                fact.isConfirmed(),
                fact.getLocator()
        );
    }

    private ProfileWorkExperienceItem parseStoredWorkExperience(ProfileFact fact) {
        JsonNode node = parseJsonObjectOrNull(fact.getValue());
        String company = node != null ? Optional.ofNullable(readTrimmedText(node, "company")).orElse("") : "";
        String role = node != null ? Optional.ofNullable(readTrimmedText(node, "role")).orElse("") : "";
        String startDate = node != null ? readTrimmedText(node, "startDate") : null;
        String endDate = node != null ? readTrimmedText(node, "endDate") : null;
        String description = node != null ? readTrimmedText(node, "description") : null;
        String evidenceUrl = node != null ? readTrimmedText(node, "evidenceUrl") : null;
        return new ProfileWorkExperienceItem(
                fact.getId(),
                fact.getFactKey(),
                company,
                role,
                startDate,
                endDate,
                description,
                evidenceUrl,
                fact.isConfirmed(),
                fact.getLocator()
        );
    }

    private String extractFactLabel(ProfileFact fact) {
        JsonNode node = parseJsonObjectOrNull(fact.getValue());
        if (node != null) {
            String name = readTrimmedText(node, "name");
            if (name != null) {
                String level = readTrimmedText(node, "level");
                return level != null ? name + " " + level : name;
            }
            String company = readTrimmedText(node, "company");
            if (company != null) {
                return company;
            }
            String school = readTrimmedText(node, "school");
            if (school != null) {
                return school;
            }
            String text = readTrimmedText(node, "text");
            if (text != null) {
                return text;
            }
            String url = readTrimmedText(node, "url");
            if (url != null) {
                return url;
            }
        }
        return fact.getFactKey();
    }

    private String serializeProjectSectionValue(ProfileProjectItem item) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("projectKey", item.projectKey());
        payload.put("name", item.name());
        payload.put("projectCategory", item.projectCategory());
        payload.put("teamSize", item.teamSize());
        payload.put("roleName", item.roleName());
        payload.put("contribution", item.contribution());
        payload.put("result", item.result());
        payload.put("evidenceUrl", item.evidenceUrl());
        payload.put("startDate", item.startDate());
        payload.put("endDate", item.endDate());
        payload.put("technologies", item.technologies());
        return writeJson(payload);
    }

    private ActiveCareerTargetView toActiveTargetView(CareerTarget target) {
        return new ActiveCareerTargetView(
                target.getId(),
                target.getRev(),
                target.getRoleCode(),
                target.getLevel().name(),
                target.getJapaneseLevel().name(),
                target.getGoal()
        );
    }

    private FactSourceType inferSourceType(String locator) {
        String lower = locator.toLowerCase(Locale.ROOT);
        if (lower.startsWith("github:")) {
            return FactSourceType.GITHUB;
        }
        if (lower.startsWith("doc:") || lower.startsWith("import:")) {
            return FactSourceType.IMPORTED_DOCUMENT;
        }
        if (lower.startsWith("project:")) {
            return FactSourceType.PROJECT;
        }
        return FactSourceType.SELF_DECLARED;
    }

    private JsonNode parseJsonObjectOrNull(String raw) {
        if (raw == null || !raw.trim().startsWith("{")) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(raw);
            return node != null && node.isObject() ? node : null;
        } catch (JsonProcessingException ex) {
            return null;
        }
    }

    private String readTrimmedText(JsonNode node, String fieldName) {
        if (node == null || !node.has(fieldName) || node.get(fieldName).isNull()) {
            return null;
        }
        JsonNode fieldNode = node.get(fieldName);
        if (!fieldNode.isTextual()) {
            return null;
        }
        String trimmed = fieldNode.asText().trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize JSON", ex);
        }
    }

    private String serializeUpdateResponse(ProfileUpdateResponse response) {
        return writeJson(response);
    }

    private ProfileUpdateResponse deserializeUpdateResponse(String json) {
        try {
            return objectMapper.readValue(json, ProfileUpdateResponse.class);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to deserialize cached ProfileUpdateResponse", ex);
        }
    }

    private String nullToEmpty(String value) {
        return value != null ? value : "";
    }

    private record ProjectSnapshotMeta(
            String startDate,
            String endDate,
            List<String> technologies,
            String locator
    ) {
        static ProjectSnapshotMeta empty() {
            return new ProjectSnapshotMeta(null, null, List.of(), "manual");
        }
    }

    private record ValidatedProject(
            String projectKey,
            String name,
            ProjectCategory projectCategory,
            int teamSize,
            String roleName,
            String contribution,
            String result,
            String evidenceUrl,
            String startDate,
            String endDate,
            List<String> technologies,
            String locator,
            boolean confirmed
    ) {
    }

    private record ValidatedFact(
            ProfileSectionField field,
            String factKey,
            String jsonValue,
            FactSourceType sourceType,
            String locator,
            boolean confirmed,
            String label
    ) {
    }

    private record ValidatedProfile(
            List<ValidatedProject> projects,
            List<ValidatedFact> facts,
            String canonicalFingerprint
    ) {
    }
}
