package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.DataGrant;
import com.ijca.modules.identity.domain.DataGrantDecision;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DataGrantRepository extends JpaRepository<DataGrant, UUID> {

    Optional<DataGrant> findByIdAndUserId(UUID id, UUID userId);

    List<DataGrant> findByUserIdOrderByUpdatedAtDesc(UUID userId);

    List<DataGrant> findByUserIdAndPurposeAndDecision(UUID userId, String purpose, DataGrantDecision decision);
}
