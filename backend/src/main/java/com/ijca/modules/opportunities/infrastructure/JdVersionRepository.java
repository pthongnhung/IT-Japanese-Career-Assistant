package com.ijca.modules.opportunities.infrastructure;

import com.ijca.modules.opportunities.domain.JdVersion;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface JdVersionRepository extends JpaRepository<JdVersion, UUID> {

    Optional<JdVersion> findByIdAndUserId(UUID id, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT v FROM JdVersion v WHERE v.id = :id AND v.userId = :userId")
    Optional<JdVersion> findByIdAndUserIdForUpdate(@Param("id") UUID id, @Param("userId") UUID userId);

    @Query("SELECT COALESCE(MAX(v.rev), 0) FROM JdVersion v WHERE v.rootId = :rootId AND v.userId = :userId")
    int findMaxRevByRootIdAndUserId(@Param("rootId") UUID rootId, @Param("userId") UUID userId);

    List<JdVersion> findAllByUserIdAndRootIdOrderByRevAsc(UUID userId, UUID rootId);

    List<JdVersion> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
}
