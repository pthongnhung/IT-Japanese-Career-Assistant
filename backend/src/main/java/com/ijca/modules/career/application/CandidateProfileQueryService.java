package com.ijca.modules.career.application;

import com.ijca.modules.career.application.CandidateProfileView.CareerTargetView;
import com.ijca.modules.career.application.CandidateProfileView.ProfileFactView;
import com.ijca.modules.career.application.CandidateProfileView.ProfileProjectView;
import com.ijca.modules.career.application.CandidateProfileView.ProfileVersionView;
import com.ijca.modules.career.domain.CareerTarget;
import com.ijca.modules.career.domain.ProfileFact;
import com.ijca.modules.career.domain.ProfileProject;
import com.ijca.modules.career.domain.ProfileVersion;
import com.ijca.modules.career.infrastructure.CareerTargetRepository;
import com.ijca.modules.career.infrastructure.ProfileFactRepository;
import com.ijca.modules.career.infrastructure.ProfileProjectRepository;
import com.ijca.modules.career.infrastructure.ProfileVersionRepository;
import com.ijca.modules.identity.api.AccountIdentityView;
import com.ijca.modules.identity.api.IdentityAccountQuery;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service đọc dữ liệu hồ sơ nghề nghiệp và dự án giới hạn tuyệt đối theo ownerId.
 *
 * Nguyên tắc Modular Monolith:
 * - Không inject trực tiếp Repository nội bộ của module identity.
 * - Chỉ gọi qua giao diện công khai IdentityAccountQuery.
 * - Mọi truy vấn tài nguyên cá nhân đều bắt buộc có ownerId.
 */
@Service
@Transactional(readOnly = true)
public class CandidateProfileQueryService {

    private final IdentityAccountQuery identityAccountQuery;
    private final CareerTargetRepository careerTargetRepository;
    private final ProfileVersionRepository profileVersionRepository;
    private final ProfileProjectRepository profileProjectRepository;
    private final ProfileFactRepository profileFactRepository;

    public CandidateProfileQueryService(
            IdentityAccountQuery identityAccountQuery,
            CareerTargetRepository careerTargetRepository,
            ProfileVersionRepository profileVersionRepository,
            ProfileProjectRepository profileProjectRepository,
            ProfileFactRepository profileFactRepository
    ) {
        this.identityAccountQuery = identityAccountQuery;
        this.careerTargetRepository = careerTargetRepository;
        this.profileVersionRepository = profileVersionRepository;
        this.profileProjectRepository = profileProjectRepository;
        this.profileFactRepository = profileFactRepository;
    }

    public Optional<CandidateProfileView> getCurrentProfile(UUID ownerId) {
        Objects.requireNonNull(ownerId, "ownerId must not be null");

        Optional<AccountIdentityView> identityOpt = identityAccountQuery.findAccountIdentity(ownerId);
        if (identityOpt.isEmpty()) {
            return Optional.empty();
        }

        CareerTargetView activeTarget = careerTargetRepository.findByUserIdAndActiveTrue(ownerId)
                .map(this::toTargetView)
                .orElse(null);

        Optional<ProfileVersion> currentVersionOpt = profileVersionRepository.findByUserIdAndCurrentTrue(ownerId);
        if (currentVersionOpt.isEmpty()) {
            return Optional.of(new CandidateProfileView(
                    identityOpt.get(),
                    activeTarget,
                    null,
                    List.of(),
                    List.of()
            ));
        }

        ProfileVersion currentVersion = currentVersionOpt.get();
        List<ProfileProjectView> projects = profileProjectRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(ownerId, currentVersion.getId())
                .stream()
                .map(this::toProjectView)
                .toList();

        List<ProfileFactView> facts = profileFactRepository
                .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(ownerId, currentVersion.getId())
                .stream()
                .map(this::toFactView)
                .toList();

        return Optional.of(new CandidateProfileView(
                identityOpt.get(),
                activeTarget,
                toVersionView(currentVersion),
                projects,
                facts
        ));
    }

    public List<ProfileProjectView> getCurrentProjects(UUID ownerId) {
        Objects.requireNonNull(ownerId, "ownerId must not be null");
        return profileVersionRepository.findByUserIdAndCurrentTrue(ownerId)
                .map(version -> profileProjectRepository
                        .findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(ownerId, version.getId())
                        .stream()
                        .map(this::toProjectView)
                        .toList())
                .orElse(List.of());
    }

    public Optional<ProfileProjectView> getProjectOwnedBy(UUID ownerId, UUID projectId) {
        Objects.requireNonNull(ownerId, "ownerId must not be null");
        Objects.requireNonNull(projectId, "projectId must not be null");
        return profileProjectRepository.findByIdAndUserId(projectId, ownerId)
                .map(this::toProjectView);
    }

    private CareerTargetView toTargetView(CareerTarget target) {
        return new CareerTargetView(
                target.getId(),
                target.getRoleCode(),
                target.getLevel(),
                target.getJapaneseLevel(),
                target.getGoal(),
                target.getRev(),
                target.isActive()
        );
    }

    private ProfileVersionView toVersionView(ProfileVersion version) {
        return new ProfileVersionView(
                version.getId(),
                version.getRev(),
                version.getTargetId(),
                version.getParentId(),
                version.isCurrent(),
                version.getSnapshot(),
                version.getCreatedAt()
        );
    }

    private ProfileProjectView toProjectView(ProfileProject project) {
        return new ProfileProjectView(
                project.getId(),
                project.getProfileVersionId(),
                project.getProjectKey(),
                project.getName(),
                project.getProjectCategory(),
                project.getTeamSize(),
                project.getRoleName(),
                project.getContribution(),
                project.getResult(),
                project.getEvidenceUrl(),
                project.isConfirmed()
        );
    }

    private ProfileFactView toFactView(ProfileFact fact) {
        return new ProfileFactView(
                fact.getId(),
                fact.getProfileVersionId(),
                fact.getField(),
                fact.getFactKey(),
                fact.getValue(),
                fact.getSourceType(),
                fact.getSourceId(),
                fact.getLocator(),
                fact.isConfirmed()
        );
    }
}
