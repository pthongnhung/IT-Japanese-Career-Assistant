package com.ijca.modules.career.infrastructure;

import com.ijca.modules.career.domain.ProfileFact;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ của module career cho bảng profile_fact.
 * Mọi truy vấn đọc đều bắt buộc giới hạn theo userId (chủ sở hữu).
 */
public interface ProfileFactRepository extends JpaRepository<ProfileFact, UUID> {

    List<ProfileFact> findAllByUserIdAndProfileVersionIdOrderByCreatedAtAsc(
            UUID userId,
            UUID profileVersionId
    );

    List<ProfileFact> findAllByUserIdAndProfileVersionIdAndConfirmedTrueOrderByCreatedAtAsc(
            UUID userId,
            UUID profileVersionId
    );

    Optional<ProfileFact> findByIdAndUserId(UUID factId, UUID userId);

    boolean existsByIdAndUserIdNot(UUID factId, UUID userId);
}
