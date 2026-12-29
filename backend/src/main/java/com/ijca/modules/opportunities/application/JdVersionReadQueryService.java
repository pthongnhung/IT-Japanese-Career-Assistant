package com.ijca.modules.opportunities.application;

import com.ijca.modules.opportunities.api.JdVersionReadPort;
import com.ijca.modules.opportunities.api.JdVersionReadSnapshot;
import com.ijca.modules.opportunities.domain.JdRequirement;
import com.ijca.modules.opportunities.domain.JdVersion;
import com.ijca.modules.opportunities.infrastructure.JdRequirementRepository;
import com.ijca.modules.opportunities.infrastructure.JdVersionRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Triển khai cổng đọc JdVersionReadPort cho T010 (API-019).
 * Luôn cô lập theo ownerId (BR-004).
 */
@Service
public class JdVersionReadQueryService implements JdVersionReadPort {

    private final JdVersionRepository jdVersionRepository;
    private final JdRequirementRepository jdRequirementRepository;

    public JdVersionReadQueryService(
            JdVersionRepository jdVersionRepository,
            JdRequirementRepository jdRequirementRepository
    ) {
        this.jdVersionRepository = jdVersionRepository;
        this.jdRequirementRepository = jdRequirementRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<JdVersionReadSnapshot> findJdVersionForOwner(UUID ownerId, UUID jdVersionId) {
        if (ownerId == null || jdVersionId == null) {
            return Optional.empty();
        }
        Optional<JdVersion> versionOpt = jdVersionRepository.findByIdAndUserId(jdVersionId, ownerId);
        if (versionOpt.isEmpty()) {
            return Optional.empty();
        }
        JdVersion version = versionOpt.get();
        List<String> summaries = jdRequirementRepository
                .findAllByUserIdAndJdVersionIdOrderBySeqAsc(ownerId, version.getId())
                .stream()
                .map(JdRequirement::getCriterion)
                .toList();

        return Optional.of(new JdVersionReadSnapshot(
                version.getId(),
                version.getRootId(),
                version.getRev(),
                version.getApprovedAt() != null,
                version.getTaskLang(),
                version.getFeedbackLang(),
                version.getSourceUrl(),
                summaries
        ));
    }
}
