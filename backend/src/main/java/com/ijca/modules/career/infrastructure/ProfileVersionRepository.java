package com.ijca.modules.career.infrastructure;

import com.ijca.modules.career.domain.ProfileVersion;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository nội bộ của module career cho bảng profile_version.
 * Mọi truy vấn đọc đều bắt buộc giới hạn theo userId (chủ sở hữu).
 */
public interface ProfileVersionRepository extends JpaRepository<ProfileVersion, UUID> {

    Optional<ProfileVersion> findByUserIdAndCurrentTrue(UUID userId);

    Optional<ProfileVersion> findByUserIdAndRev(UUID userId, int rev);

    Optional<ProfileVersion> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByUserId(UUID userId);

    List<ProfileVersion> findAllByUserIdOrderByRevDesc(UUID userId);

    /**
     * Hạ cờ is_current = false nguyên tử trên đúng (userId, expectedRev, is_current = true).
     * Tương thích với trigger bất biến trg_profile_version_immutable (chỉ cho sửa is_current),
     * tránh vi phạm Partial Unique Index uq_profile_version_current_user và chống ghi đè đồng thời.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE ProfileVersion pv
               SET pv.current = false
             WHERE pv.userId = :userId
               AND pv.rev = :expectedRev
               AND pv.current = true
            """)
    int deactivateCurrentIfRevisionMatches(
            @Param("userId") UUID userId,
            @Param("expectedRev") int expectedRev
    );
}
