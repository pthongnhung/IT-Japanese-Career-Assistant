package com.ijca.modules.career.infrastructure;

import com.ijca.modules.career.domain.CareerTarget;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ của module career cho bảng career_target.
 * Mọi truy vấn đọc đều bắt buộc giới hạn theo userId (chủ sở hữu).
 */
public interface CareerTargetRepository extends JpaRepository<CareerTarget, UUID> {

    Optional<CareerTarget> findByUserIdAndActiveTrue(UUID userId);

    Optional<CareerTarget> findByUserIdAndRev(UUID userId, int rev);

    Optional<CareerTarget> findByIdAndUserId(UUID id, UUID userId);

    List<CareerTarget> findAllByUserIdOrderByRevDesc(UUID userId);
}
