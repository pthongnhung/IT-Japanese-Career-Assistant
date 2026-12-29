package com.ijca.modules.opportunities.infrastructure;

import com.ijca.modules.opportunities.domain.MatchResultItem;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ của module opportunities cho bảng match_result_item (T009).
 * Mọi truy vấn đều giới hạn theo userId (BR-004).
 */
public interface MatchResultItemRepository extends JpaRepository<MatchResultItem, UUID> {

    List<MatchResultItem> findAllByUserIdAndMatchResultIdOrderByPriorityRankAscSeqAsc(
            UUID userId,
            UUID matchResultId
    );
}
