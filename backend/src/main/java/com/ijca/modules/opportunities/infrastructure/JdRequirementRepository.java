package com.ijca.modules.opportunities.infrastructure;

import com.ijca.modules.opportunities.domain.JdRequirement;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JdRequirementRepository extends JpaRepository<JdRequirement, UUID> {

    List<JdRequirement> findAllByUserIdAndJdVersionIdOrderBySeqAsc(UUID userId, UUID jdVersionId);

    Optional<JdRequirement> findByIdAndUserId(UUID id, UUID userId);
}
