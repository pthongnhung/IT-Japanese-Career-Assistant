package com.ijca.modules.opportunities.infrastructure;

import com.ijca.modules.opportunities.domain.MatchResult;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ của module opportunities cho bảng match_result (T009).
 * Mọi truy vấn đều giới hạn theo userId (BR-004).
 */
public interface MatchResultRepository extends JpaRepository<MatchResult, UUID> {

    Optional<MatchResult> findByIdAndUserId(UUID id, UUID userId);

    List<MatchResult> findAllByUserIdAndJdVersionIdOrderByCreatedAtDesc(UUID userId, UUID jdVersionId);
}
