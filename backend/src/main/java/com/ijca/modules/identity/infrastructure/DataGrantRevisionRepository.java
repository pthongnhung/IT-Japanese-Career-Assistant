package com.ijca.modules.identity.infrastructure;

import com.ijca.modules.identity.domain.DataGrantRevision;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DataGrantRevisionRepository extends JpaRepository<DataGrantRevision, UUID> {

    List<DataGrantRevision> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
