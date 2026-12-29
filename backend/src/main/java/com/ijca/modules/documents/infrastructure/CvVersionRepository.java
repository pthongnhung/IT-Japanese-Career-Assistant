package com.ijca.modules.documents.infrastructure;

import com.ijca.modules.documents.domain.CvVersion;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ cho bảng cv_version (T010, API-019, AUX-009).
 * Mọi truy vấn đều giới hạn theo userId (BR-004).
 */
public interface CvVersionRepository extends JpaRepository<CvVersion, UUID> {

    Optional<CvVersion> findByIdAndUserId(UUID id, UUID userId);

    List<CvVersion> findAllByUserIdAndCvIdOrderByRevAsc(UUID userId, UUID cvId);
}
