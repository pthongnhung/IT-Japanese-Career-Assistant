package com.ijca.shared.seed;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ijca.modules.career.api.CareerSeedCommand;
import com.ijca.modules.career.api.CareerSeedCommand.ProjectSeedItem;
import com.ijca.modules.career.api.CareerSeedPort;
import com.ijca.modules.identity.api.IdentitySeedCommand;
import com.ijca.modules.identity.api.IdentitySeedPort;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Bộ nạp dữ liệu mẫu (Demo Candidate Seeder) tách hoàn toàn khỏi lịch sử Flyway schema migration.
 *
 * Điều kiện kích hoạt KÉP để đảm bảo tuyệt đối không chạy ở production:
 * 1) Active profile phải thuộc {"local", "test"}.
 * 2) Cấu hình app.seed.demo.enabled=true (mặc định là false).
 *
 * Nguồn dữ liệu: classpath:seed/ung-vien.json (đồng bộ 1:1 với docs/ijca/mau/ung-vien.json).
 * Tính chất: Idempotent — chạy lại nhiều lần không sinh dữ liệu trùng lặp.
 */
@Component
@Profile({"local", "test"})
@ConditionalOnProperty(name = "app.seed.demo.enabled", havingValue = "true", matchIfMissing = false)
public class DemoCandidateSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoCandidateSeeder.class);
    private static final String SEED_RESOURCE_PATH = "seed/ung-vien.json";

    private final IdentitySeedPort identitySeedPort;
    private final CareerSeedPort careerSeedPort;
    private final ObjectMapper objectMapper;

    public DemoCandidateSeeder(
            IdentitySeedPort identitySeedPort,
            CareerSeedPort careerSeedPort,
            ObjectMapper objectMapper
    ) {
        this.identitySeedPort = identitySeedPort;
        this.careerSeedPort = careerSeedPort;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        seedDemoCandidates();
    }

    @Transactional
    public void seedDemoCandidates() {
        SeedDataset dataset = loadDataset();
        for (CandidateRecord candidate : dataset.ungVien()) {
            UUID ownerId = UUID.fromString(candidate.ownerId());

            identitySeedPort.ensureDemoIdentity(new IdentitySeedCommand(
                    ownerId,
                    candidate.email(),
                    candidate.uiLang(),
                    candidate.taskLang(),
                    candidate.feedbackLang(),
                    candidate.zone()
            ));

            List<ProjectSeedItem> projectItems = candidate.projects().stream()
                    .map(p -> new ProjectSeedItem(
                            p.name(),
                            p.teamSize(),
                            p.contribution(),
                            p.result()
                    ))
                    .toList();

            careerSeedPort.ensureDemoCareerProfile(new CareerSeedCommand(
                    ownerId,
                    candidate.target().roleCode(),
                    candidate.target().level(),
                    candidate.target().japaneseLevel(),
                    candidate.target().goal(),
                    projectItems
            ));
        }

        log.info("DemoCandidateSeeder completed idempotent seed for {} demo candidate(s).", dataset.ungVien().size());
    }

    private SeedDataset loadDataset() {
        ClassPathResource resource = new ClassPathResource(SEED_RESOURCE_PATH);
        try (InputStream inputStream = resource.getInputStream()) {
            return objectMapper.readValue(inputStream, SeedDataset.class);
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to load demo seed dataset from " + SEED_RESOURCE_PATH, ex);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SeedDataset(List<CandidateRecord> ungVien) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CandidateRecord(
            String ownerId,
            String email,
            String uiLang,
            String taskLang,
            String feedbackLang,
            String zone,
            TargetRecord target,
            List<ProjectRecord> projects
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TargetRecord(
            String roleCode,
            String level,
            String japaneseLevel,
            String goal
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ProjectRecord(
            String name,
            int teamSize,
            String contribution,
            String result
    ) {
    }
}
