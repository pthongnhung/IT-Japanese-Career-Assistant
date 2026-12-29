package com.ijca.modules.documents.infrastructure;

import com.ijca.modules.documents.domain.CvTemplate;
import com.ijca.modules.documents.domain.CvTemplateStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository cho bảng cv_template (T010, AUX-026, API-019).
 */
public interface CvTemplateRepository extends JpaRepository<CvTemplate, UUID> {

    List<CvTemplate> findAllByStatusOrderByCodeAsc(CvTemplateStatus status);

    List<CvTemplate> findAllByOrderByCodeAsc();
}
