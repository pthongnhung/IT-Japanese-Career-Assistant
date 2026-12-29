package com.ijca.modules.career.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.api.CareerMatchEvidencePort;
import com.ijca.modules.career.api.CareerTargetSnapshot;
import com.ijca.modules.career.api.ProfileCertificationItem;
import com.ijca.modules.career.api.ProfileFactItem;
import com.ijca.modules.career.api.ProfileMatchSnapshot;
import com.ijca.modules.career.api.ProfileProjectItem;
import com.ijca.modules.career.api.ProfileWorkExperienceItem;
import com.ijca.modules.career.domain.CareerTarget;
import com.ijca.modules.career.domain.CertificationStatus;
import com.ijca.modules.career.domain.ProfileFact;
import com.ijca.modules.career.domain.ProfileProject;
import com.ijca.modules.career.domain.ProfileSectionField;
import com.ijca.modules.career.domain.ProfileVersion;
import com.ijca.modules.career.infrastructure.CareerTargetRepository;
import com.ijca.modules.career.infrastructure.ProfileFactRepository;
import com.ijca.modules.career.infrastructure.ProfileProjectRepository;
import com.ijca.modules.career.infrastructure.ProfileVersionRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Triển khai cổng đọc CareerMatchEvidencePort cho T009 (API-026).
 * Luôn cô lập theo ownerId (BR-004) và đọc chính xác dữ kiện của profileVersionId / targetId được yêu cầu.
 */
@Service
public class CareerMatchEvidenceQueryService implements CareerMatchEvidencePort {

    private final CareerTargetRepository careerTargetRepository;
    private final ProfileVersionRepository profileVersionRepository;
    private final ProfileProjectRepository profileProjectRepository;
    private final ProfileFactRepository profileFactRepository;
    private final ObjectMapper objectMapper;

    public CareerMatchEvidenceQueryService(
            CareerTargetRepository careerTargetRepository,
            ProfileVersionRepository profileVersionRepository,
            ProfileProjectRepository profileProjectRepository,
            ProfileFactRepository profileFactRepository,
            ObjectMapper objectMapper
    ) {
        this.careerTargetRepository = careerTargetRepository;
        this.profileVersionRepository = profileVersionRepository;
        this.profileProjectRepository = profileProjectRepository;
        this.profileFactRepository = profileFactRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CareerTargetSnapshot> findTargetForOwner(UUID ownerId, UUID targetId) {
        if (ownerId == null || targetId == null) {
            return Optional.empty();
        }
        Optional<CareerTarget> targetOpt = careerTargetRepository.findByIdAndUserId(targetId, ownerId);
        if (targetOpt.isEmpty()) {
            return Optional.empty();
        }
        CareerTarget target = targetOpt.get();
        UUID latestActiveId = careerTargetRepository.findByUserIdAndActiveTrue(ownerId)
                .map(CareerTarget::getId)
                .orElse(null);

        return Optional.of(new CareerTargetSnapshot(
                target.getId(),
                target.getRev(),
                target.isActive(),
                latestActiveId,
                target.getRoleCode(),
                target.getLevel().name(),
                target.getJapaneseLevel().name(),
                target.getGoal()
        ));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ProfileMatchSnapshot> findProfileVersionForOwner(UUID ownerId, UUID profileVersionId) {
        if (ownerId == null || profileVersionId == null) {
            return Optional.empty();
        }
        Optional<ProfileVersion> versionOpt = profileVersionRepository.findByIdAndUserId(profileVersionId, ownerId);
        if (versionOpt.isEmpty()) {
            return Optional.empty();
        }

        ProfileVersion version = versionOpt.get();
        UUID latestCurrentId = profileVersionRepository.findByUserIdAndCurrentTrue(ownerId)
                .map(ProfileVersion::getId)
                .orElse(null);

        List<ProfileProject> storedProjects = profileProjectRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(ownerId, version.getId());
        List<ProfileFact> storedFacts = profileFactRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(ownerId, version.getId());

        Map<String, ProjectMeta> projectMetaByKey = extractProjectMeta(version.getSnapshot());
        List<ProfileProjectItem> projectItems = new ArrayList<>(storedProjects.size());
        for (ProfileProject project : storedProjects) {
            ProjectMeta meta = projectMetaByKey.getOrDefault(project.getProjectKey(), ProjectMeta.empty());
            projectItems.add(new ProfileProjectItem(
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
            ));
        }

        List<ProfileWorkExperienceItem> workExperiences = new ArrayList<>();
        List<ProfileCertificationItem> certifications = new ArrayList<>();
        List<ProfileFactItem> facts = new ArrayList<>(storedFacts.size());

        for (ProfileFact fact : storedFacts) {
            facts.add(new ProfileFactItem(
                    fact.getId(),
                    fact.getField(),
                    fact.getFactKey(),
                    fact.getValue(),
                    fact.getSourceType().name(),
                    fact.getLocator(),
                    fact.isConfirmed()
            ));
            if (ProfileSectionField.WORK_EXPERIENCE.name().equals(fact.getField())) {
                workExperiences.add(parseWorkExperience(fact));
            } else if (ProfileSectionField.CERTIFICATION.name().equals(fact.getField())) {
                certifications.add(parseCertification(fact));
            }
        }

        return Optional.of(new ProfileMatchSnapshot(
                version.getId(),
                version.getRev(),
                version.isCurrent(),
                version.getTargetId(),
                latestCurrentId,
                List.copyOf(projectItems),
                List.copyOf(workExperiences),
                List.copyOf(certifications),
                List.copyOf(facts)
        ));
    }

    private Map<String, ProjectMeta> extractProjectMeta(String snapshotJson) {
        Map<String, ProjectMeta> map = new HashMap<>();
        JsonNode root = parseJsonObjectOrNull(snapshotJson);
        if (root == null || !root.has("projects") || !root.get("projects").isArray()) {
            return map;
        }
        for (JsonNode node : root.get("projects")) {
            String key = readTrimmedText(node, "projectKey");
            if (key == null) {
                continue;
            }
            String startDate = readTrimmedText(node, "startDate");
            String endDate = readTrimmedText(node, "endDate");
            String locator = Optional.ofNullable(readTrimmedText(node, "locator")).orElse("manual");
            List<String> technologies = new ArrayList<>();
            if (node.has("technologies") && node.get("technologies").isArray()) {
                for (JsonNode tech : node.get("technologies")) {
                    if (tech.isTextual() && !tech.asText().isBlank()) {
                        technologies.add(tech.asText().trim());
                    }
                }
            }
            map.put(key, new ProjectMeta(startDate, endDate, List.copyOf(technologies), locator));
        }
        return map;
    }

    private ProfileCertificationItem parseCertification(ProfileFact fact) {
        JsonNode node = parseJsonObjectOrNull(fact.getValue());
        String name = node != null ? Optional.ofNullable(readTrimmedText(node, "name")).orElse(fact.getFactKey()) : fact.getFactKey();
        String level = node != null ? readTrimmedText(node, "level") : null;
        String status = node != null
                ? Optional.ofNullable(readTrimmedText(node, "status")).orElse(CertificationStatus.PLANNED.name())
                : CertificationStatus.PLANNED.name();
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

    private ProfileWorkExperienceItem parseWorkExperience(ProfileFact fact) {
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

    private static String readTrimmedText(JsonNode node, String field) {
        if (node == null || !node.has(field) || node.get(field).isNull()) {
            return null;
        }
        String text = node.get(field).asText();
        return text == null || text.isBlank() ? null : text.trim();
    }

    private record ProjectMeta(String startDate, String endDate, List<String> technologies, String locator) {
        static ProjectMeta empty() {
            return new ProjectMeta(null, null, List.of(), "manual");
        }
    }
}
