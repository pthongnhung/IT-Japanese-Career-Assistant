package com.ijca.modules.opportunities.infrastructure;

import com.ijca.modules.opportunities.domain.JdVersion;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JdVersionRepository extends JpaRepository<JdVersion, UUID> {

    Optional<JdVersion> findByIdAndUserId(UUID id, UUID userId);

    List<JdVersion> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
}
