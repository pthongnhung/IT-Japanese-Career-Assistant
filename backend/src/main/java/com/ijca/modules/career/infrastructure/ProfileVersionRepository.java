package com.ijca.modules.career.infrastructure;

import com.ijca.modules.career.domain.ProfileVersion;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ của module career cho bảng profile_version.
 * Mọi truy vấn đọc đều bắt buộc giới hạn theo userId (chủ sở hữu).
 */
public interface ProfileVersionRepository extends JpaRepository<ProfileVersion, UUID> {

    Optional<ProfileVersion> findByUserIdAndCurrentTrue(UUID userId);

    Optional<ProfileVersion> findByUserIdAndRev(UUID userId, int rev);

    Optional<ProfileVersion> findByIdAndUserId(UUID id, UUID userId);

    List<ProfileVersion> findAllByUserIdOrderByRevDesc(UUID userId);
}
