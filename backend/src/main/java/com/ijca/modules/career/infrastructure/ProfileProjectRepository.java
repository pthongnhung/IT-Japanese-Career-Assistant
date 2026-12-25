package com.ijca.modules.career.infrastructure;

import com.ijca.modules.career.domain.ProfileProject;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ của module career cho bảng profile_project.
 * Mọi truy vấn đọc đều bắt buộc giới hạn theo userId (chủ sở hữu).
 */
public interface ProfileProjectRepository extends JpaRepository<ProfileProject, UUID> {

    List<ProfileProject> findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(
            UUID userId,
            UUID profileVersionId
    );

    Optional<ProfileProject> findByIdAndUserId(UUID projectId, UUID userId);

    Optional<ProfileProject> findByUserIdAndProfileVersionIdAndProjectKey(
            UUID userId,
            UUID profileVersionId,
            String projectKey
    );

    boolean existsByIdAndUserIdNot(UUID projectId, UUID userId);
}
