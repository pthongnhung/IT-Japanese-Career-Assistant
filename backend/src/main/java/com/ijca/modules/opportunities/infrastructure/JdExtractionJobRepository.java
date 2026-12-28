package com.ijca.modules.opportunities.infrastructure;

import com.ijca.modules.opportunities.domain.JdExtractionJob;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JdExtractionJobRepository extends JpaRepository<JdExtractionJob, UUID> {

    Optional<JdExtractionJob> findByIdAndUserId(UUID id, UUID userId);
}
