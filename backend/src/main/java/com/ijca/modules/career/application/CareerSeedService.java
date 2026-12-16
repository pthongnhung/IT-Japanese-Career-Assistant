package com.ijca.modules.career.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.api.CareerSeedCommand;
import com.ijca.modules.career.api.CareerSeedCommand.ProjectSeedItem;
import com.ijca.modules.career.api.CareerSeedPort;
import com.ijca.modules.career.domain.CareerLevel;
import com.ijca.modules.career.domain.CareerTarget;
import com.ijca.modules.career.domain.JapaneseLevel;
import com.ijca.modules.career.domain.ProfileProject;
import com.ijca.modules.career.domain.ProfileVersion;
import com.ijca.modules.career.infrastructure.CareerTargetRepository;
import com.ijca.modules.career.infrastructure.ProfileProjectRepository;
import com.ijca.modules.career.infrastructure.ProfileVersionRepository;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service nạp dữ liệu mẫu idempotent cho module career (chỉ chạy khi DemoCandidateSeeder được bật).
 *
 * Bảo đảm tuyệt đối:
 * - Không tạo bản ghi trùng lặp khi chạy lại nhiều lần.
 * - profile_project.confirmed luôn giữ FALSE (không tự xác nhận thay ứng viên).
 * - Không tự suy diễn vai trò, phân loại dự án, kết quả hay chứng chỉ.
 */
@Service
public class CareerSeedService implements CareerSeedPort {

    private final CareerTargetRepository careerTargetRepository;
    private final ProfileVersionRepository profileVersionRepository;
    private final ProfileProjectRepository profileProjectRepository;
    private final ObjectMapper objectMapper;

    public CareerSeedService(
            CareerTargetRepository careerTargetRepository,
            ProfileVersionRepository profileVersionRepository,
            ProfileProjectRepository profileProjectRepository,
            ObjectMapper objectMapper
    ) {
        this.careerTargetRepository = careerTargetRepository;
        this.profileVersionRepository = profileVersionRepository;
        this.profileProjectRepository = profileProjectRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void ensureDemoCareerProfile(CareerSeedCommand command) {
        Instant now = Instant.now();

        CareerTarget target = careerTargetRepository.findByUserIdAndRev(command.ownerId(), 1)
                .orElseGet(() -> careerTargetRepository.save(new CareerTarget(
                        deterministicUuid("demo-target:" + command.ownerId() + ":v1"),
                        command.ownerId(),
                        command.roleCode(),
                        CareerLevel.fromRaw(command.level()),
                        JapaneseLevel.fromRaw(command.japaneseLevel()),
                        command.goal(),
                        1,
                        true,
                        now
                )));

        ProfileVersion version = profileVersionRepository.findByUserIdAndRev(command.ownerId(), 1)
                .orElseGet(() -> profileVersionRepository.save(new ProfileVersion(
                        deterministicUuid("demo-profile-version:" + command.ownerId() + ":v1"),
                        command.ownerId(),
                        1,
                        target.getId(),
                        null,
                        true,
                        buildInitialSnapshot(command),
                        now
                )));

        for (ProjectSeedItem item : command.projects()) {
            String projectKey = toProjectKey(item.name());
            if (profileProjectRepository
                    .findByUserIdAndProfileVersionIdAndProjectKey(command.ownerId(), version.getId(), projectKey)
                    .isEmpty()) {
                ProfileProject project = new ProfileProject(
                        deterministicUuid("demo-project:" + command.ownerId() + ":v1:" + projectKey),
                        command.ownerId(),
                        version.getId(),
                        projectKey,
                        item.name(),
                        null,          // Không tự suy diễn project_category từ file mẫu
                        item.teamSize(),
                        null,          // Không tự suy diễn role_name
                        item.contribution(),
                        item.result(), // Giữ nguyên NULL theo ung-vien.json
                        null,          // Không tự suy diễn evidence_url
                        false,         // Mặc định FALSE - chỉ TRUE khi chủ hồ sơ xác nhận
                        now
                );
                profileProjectRepository.save(project);
            }
        }
    }

    private String buildInitialSnapshot(CareerSeedCommand command) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", 1);
        root.put("source", "demo-seed");

        List<Map<String, Object>> projectSnapshots = command.projects().stream()
                .map(item -> {
                    Map<String, Object> p = new LinkedHashMap<>();
                    p.put("projectKey", toProjectKey(item.name()));
                    p.put("name", item.name());
                    p.put("teamSize", item.teamSize());
                    p.put("contribution", item.contribution());
                    p.put("result", item.result());
                    p.put("confirmed", false);
                    return p;
                })
                .toList();
        root.put("projects", projectSnapshots);

        try {
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize initial profile snapshot", ex);
        }
    }

    public static String toProjectKey(String name) {
        String normalized = Normalizer.normalize(name.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd')
                .replace('Đ', 'd')
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Project name cannot produce a valid projectKey");
        }
        return normalized;
    }

    private static UUID deterministicUuid(String seed) {
        return UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8));
    }
}
