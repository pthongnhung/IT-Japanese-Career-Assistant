package com.ijca.modules.career.infrastructure;

import com.ijca.modules.career.domain.CareerTarget;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Repository nội bộ của module career cho bảng career_target.
 * Mọi truy vấn đọc/ghi đều bắt buộc giới hạn theo userId (chủ sở hữu).
 */
public interface CareerTargetRepository extends JpaRepository<CareerTarget, UUID> {

    Optional<CareerTarget> findByUserIdAndActiveTrue(UUID userId);

    Optional<CareerTarget> findByUserIdAndRev(UUID userId, int rev);

    Optional<CareerTarget> findByIdAndUserId(UUID id, UUID userId);

    boolean existsByUserId(UUID userId);

    List<CareerTarget> findAllByUserIdOrderByRevDesc(UUID userId);

    /**
     * Hạ cờ active nguyên tử trên dòng mục tiêu đang hoạt động khớp đúng (userId, expectedRev).
     * Thực thi & flush trước khi chèn bản mới để bảo đảm:
     * 1. Không vi phạm Partial Unique Index uq_career_target_active_user.
     * 2. Chống ghi đè đồng thời (hai request cùng If-Match: "vN" chỉ 1 request cập nhật được 1 dòng).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE CareerTarget ct
               SET ct.active = false
             WHERE ct.userId = :userId
               AND ct.rev = :expectedRev
               AND ct.active = true
            """)
    int deactivateActiveIfRevisionMatches(
            @Param("userId") UUID userId,
            @Param("expectedRev") int expectedRev
    );
}
