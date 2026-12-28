package com.ijca.modules.opportunities.infrastructure;

import com.ijca.modules.opportunities.domain.JdRequirement;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JdRequirementRepository extends JpaRepository<JdRequirement, UUID> {

    List<JdRequirement> findAllByUserIdAndJdVersionIdOrderBySeqAsc(UUID userId, UUID jdVersionId);
}
