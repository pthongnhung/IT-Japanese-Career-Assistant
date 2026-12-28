package com.ijca.modules.opportunities.infrastructure;

import com.ijca.modules.opportunities.domain.JdRequirementDecision;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JdRequirementDecisionRepository extends JpaRepository<JdRequirementDecision, UUID> {

    List<JdRequirementDecision> findAllByUserIdAndJdVersionIdOrderBySeqAsc(UUID userId, UUID jdVersionId);
}
