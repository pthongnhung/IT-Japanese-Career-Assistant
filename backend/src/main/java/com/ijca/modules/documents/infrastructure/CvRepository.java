package com.ijca.modules.documents.infrastructure;

import com.ijca.modules.documents.domain.Cv;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository nội bộ cho bảng cv (T010, API-019, AUX-009).
 * Mọi truy vấn đều giới hạn theo userId (BR-004).
 */
public interface CvRepository extends JpaRepository<Cv, UUID> {

    Optional<Cv> findByIdAndUserId(UUID id, UUID userId);

    List<Cv> findAllByUserIdAndArchivedAtIsNullOrderByUpdatedAtDescIdDesc(UUID userId);
}
