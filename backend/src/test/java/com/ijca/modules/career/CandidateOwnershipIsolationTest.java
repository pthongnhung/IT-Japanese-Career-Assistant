package com.ijca.modules.career;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ijca.modules.career.application.CandidateProfileQueryService;
import com.ijca.modules.career.application.CandidateProfileView;
import com.ijca.modules.career.application.CandidateProfileView.ProfileProjectView;
import com.ijca.modules.career.domain.CareerLevel;
import com.ijca.modules.career.domain.JapaneseLevel;
import com.ijca.shared.seed.DemoCandidateSeeder;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Bộ kiểm thử tích hợp trên PostgreSQL 16 thật (Testcontainers) cho T002:
 * - Flyway V1 từ DB rỗng + Hibernate validate.
 * - Nạp 2 ứng viên mẫu tách biệt khi bật app.seed.demo.enabled=true.
 * - Phân tách chủ sở hữu ở tầng Query Service và tầng Composite FK của PostgreSQL.
 * - Ràng buộc Unique, Partial Unique Index, Check Constraint, Immutability và Idempotency.
 */
@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = "app.seed.demo.enabled=true")
@Testcontainers
class CandidateOwnershipIsolationTest {

    private static final UUID OWNER_A = UUID.fromString("10000000-0000-4000-8000-000000000001");
    private static final UUID OWNER_B = UUID.fromString("10000000-0000-4000-8000-000000000002");

    @Container
    static final PostgreSQLContainer<?> SEEDED_POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("ijca_test_seeded")
                    .withUsername("ijca_test")
                    .withPassword("ijca_test_password");

    @DynamicPropertySource
    static void configureSeededDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", SEEDED_POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", SEEDED_POSTGRES::getUsername);
        registry.add("spring.datasource.password", SEEDED_POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", SEEDED_POSTGRES::getDriverClassName);
    }

    @Autowired
    private CandidateProfileQueryService candidateProfileQueryService;

    @Autowired
    private DemoCandidateSeeder demoCandidateSeeder;

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void seededDatabaseContainsExactlyTwoDemoAccountsWithExactSampleValues() {
        assertThat(countRows("account")).isEqualTo(2);
        assertThat(countRows("preference")).isEqualTo(2);
        assertThat(countRows("career_target")).isEqualTo(2);
        assertThat(countRows("profile_version")).isEqualTo(2);
        assertThat(countRows("profile_project")).isEqualTo(2);

        CandidateProfileView profileA = candidateProfileQueryService.getCurrentProfile(OWNER_A).orElseThrow();
        assertThat(profileA.identity().email()).isEqualTo("demo-a@example.com");
        assertThat(profileA.identity().uiLang()).isEqualTo("vi");
        assertThat(profileA.identity().taskLang()).isEqualTo("ja");
        assertThat(profileA.identity().feedbackLang()).isEqualTo("vi");
        assertThat(profileA.identity().zone()).isEqualTo("Asia/Ho_Chi_Minh");
        assertThat(profileA.activeTarget().roleCode()).isEqualTo("BACKEND");
        assertThat(profileA.activeTarget().level()).isEqualTo(CareerLevel.INTERN);
        assertThat(profileA.activeTarget().japaneseLevel()).isEqualTo(JapaneseLevel.N4);
        assertThat(profileA.activeTarget().goal()).isEqualTo("Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật.");

        CandidateProfileView profileB = candidateProfileQueryService.getCurrentProfile(OWNER_B).orElseThrow();
        assertThat(profileB.identity().email()).isEqualTo("demo-b@example.com");
        assertThat(profileB.identity().uiLang()).isEqualTo("ja");
        assertThat(profileB.identity().taskLang()).isEqualTo("ja");
        assertThat(profileB.identity().feedbackLang()).isEqualTo("vi");
        assertThat(profileB.identity().zone()).isEqualTo("Asia/Tokyo");
        assertThat(profileB.activeTarget().roleCode()).isEqualTo("FRONTEND");
        assertThat(profileB.activeTarget().level()).isEqualTo(CareerLevel.INTERN);
        assertThat(profileB.activeTarget().japaneseLevel()).isEqualTo(JapaneseLevel.N3);
        assertThat(profileB.activeTarget().goal()).isEqualTo("Trình bày dự án giao diện bằng tiếng Nhật.");
    }

    @Test
    void ownerAOnlyReadsProjectAAndOwnerBOnlyReadsProjectB() {
        List<ProfileProjectView> projectsA = candidateProfileQueryService.getCurrentProjects(OWNER_A);
        List<ProfileProjectView> projectsB = candidateProfileQueryService.getCurrentProjects(OWNER_B);

        assertThat(projectsA)
                .hasSize(1)
                .extracting(ProfileProjectView::name)
                .containsExactly("Lịch mượn sách")
                .doesNotContain("Trình quản lý sự kiện");

        assertThat(projectsB)
                .hasSize(1)
                .extracting(ProfileProjectView::name)
                .containsExactly("Trình quản lý sự kiện")
                .doesNotContain("Lịch mượn sách");

        assertThat(projectsA.get(0).teamSize()).isEqualTo(3);
        assertThat(projectsA.get(0).contribution())
                .isEqualTo("Viết REST API mượn và trả sách bằng Java, Spring Boot và PostgreSQL.");
        assertThat(projectsA.get(0).result()).isNull();

        assertThat(projectsB.get(0).teamSize()).isEqualTo(1);
        assertThat(projectsB.get(0).contribution())
                .isEqualTo("Xây dựng biểu mẫu và bộ lọc sự kiện bằng React.");
        assertThat(projectsB.get(0).result()).isNull();
    }

    @Test
    void ownerACannotReadOwnerBProjectByProjectId() {
        UUID projectBId = candidateProfileQueryService.getCurrentProjects(OWNER_B).get(0).id();

        Optional<ProfileProjectView> crossOwnerLookup =
                candidateProfileQueryService.getProjectOwnedBy(OWNER_A, projectBId);
        Optional<ProfileProjectView> legitimateLookup =
                candidateProfileQueryService.getProjectOwnedBy(OWNER_B, projectBId);

        assertThat(crossOwnerLookup).isEmpty();
        assertThat(legitimateLookup).isPresent();
        assertThat(legitimateLookup.get().name()).isEqualTo("Trình quản lý sự kiện");
    }

    @Test
    void unconfirmedFactsAndProjectsRemainFalseByDefault() {
        ProfileProjectView projectA = candidateProfileQueryService.getCurrentProjects(OWNER_A).get(0);
        ProfileProjectView projectB = candidateProfileQueryService.getCurrentProjects(OWNER_B).get(0);

        assertThat(projectA.confirmed()).isFalse();
        assertThat(projectB.confirmed()).isFalse();
        assertThat(projectA.roleName()).isNull();
        assertThat(projectB.roleName()).isNull();

        // Chèn trực tiếp bằng SQL bỏ qua cột confirmed để kiểm tra DEFAULT FALSE ở mức PostgreSQL
        UUID versionAId = candidateProfileQueryService.getCurrentProfile(OWNER_A).orElseThrow().currentProfile().id();
        UUID factId = UUID.randomUUID();
        jdbcTemplate.update(
                """
                INSERT INTO profile_fact (id, user_id, profile_version_id, field, fact_key, value)
                VALUES (?, ?, ?, 'CERTIFICATION', 'jlpt-n3-waiting', '{"status":"WAITING_RESULT"}'::jsonb)
                """,
                factId,
                OWNER_A,
                versionAId
        );

        Boolean confirmedInDb = jdbcTemplate.queryForObject(
                "SELECT confirmed FROM profile_fact WHERE id = ?",
                Boolean.class,
                factId
        );
        assertThat(confirmedInDb).isFalse();

        // Dọn bản ghi thử nghiệm để giữ trạng thái sạch cho các test khác
        jdbcTemplate.update("DELETE FROM profile_fact WHERE id = ?", factId);
    }

    @Test
    void databaseRejectsCrossOwnerProjectAttachmentViaCompositeForeignKey() {
        UUID versionAId = candidateProfileQueryService.getCurrentProfile(OWNER_A).orElseThrow().currentProfile().id();

        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO profile_project (id, user_id, profile_version_id, project_key, name, team_size, contribution)
                VALUES (?, ?, ?, 'cross-owner-project', 'Dự án trái chủ', 1, 'Cố gắn dự án user B vào hồ sơ user A')
                """,
                UUID.randomUUID(),
                OWNER_B,
                versionAId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsCrossOwnerTargetAndParentProfileVersionViaCompositeForeignKeys() {
        UUID targetBId = candidateProfileQueryService.getCurrentProfile(OWNER_B).orElseThrow().activeTarget().id();
        UUID versionBId = candidateProfileQueryService.getCurrentProfile(OWNER_B).orElseThrow().currentProfile().id();

        // Tài khoản A cố tham chiếu career_target của tài khoản B
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO profile_version (id, user_id, rev, target_id, parent_id, is_current, snapshot)
                VALUES (?, ?, 99, ?, NULL, FALSE, '{}'::jsonb)
                """,
                UUID.randomUUID(),
                OWNER_A,
                targetBId
        )).isInstanceOf(DataIntegrityViolationException.class);

        // Tài khoản A cố tham chiếu parent profile_version của tài khoản B
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO profile_version (id, user_id, rev, target_id, parent_id, is_current, snapshot)
                VALUES (?, ?, 100, NULL, ?, FALSE, '{}'::jsonb)
                """,
                UUID.randomUUID(),
                OWNER_A,
                versionBId
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void databaseRejectsDuplicateEmailAndDuplicateActiveCareerTargetAndBlankRoleCode() {
        // 1. Trùng email_key
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO account (id, email_key, password_hash, status)
                VALUES (?, 'demo-a@example.com', '{disabled}duplicate-test', 'PENDING')
                """,
                UUID.randomUUID()
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 2. Hai career_target cùng is_active = TRUE cho cùng 1 user
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO career_target (id, user_id, role_code, level, japanese_level, goal, rev, is_active)
                VALUES (?, ?, 'QA', 'FRESHER', 'N3', 'Mục tiêu thử nghiệm trùng active.', 2, TRUE)
                """,
                UUID.randomUUID(),
                OWNER_A
        )).isInstanceOf(DataIntegrityViolationException.class);

        // 3. role_code chỉ chứa khoảng trắng
        assertThatThrownBy(() -> jdbcTemplate.update(
                """
                INSERT INTO career_target (id, user_id, role_code, level, japanese_level, goal, rev, is_active)
                VALUES (?, ?, '   ', 'FRESHER', 'N3', 'Mục tiêu có role_code rỗng.', 3, FALSE)
                """,
                UUID.randomUUID(),
                OWNER_A
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void profileVersionContentIsImmutableAtDatabaseLevel() {
        UUID versionAId = candidateProfileQueryService.getCurrentProfile(OWNER_A).orElseThrow().currentProfile().id();

        assertThatThrownBy(() -> jdbcTemplate.update(
                "UPDATE profile_version SET snapshot = '{\"tampered\":true}'::jsonb WHERE id = ?",
                versionAId
        )).isInstanceOf(Exception.class);
    }

    @Test
    void rerunningFlywayMigrationAndDemoSeederDoesNotCreateDuplicates() {
        var migrateResult = flyway.migrate();
        assertThat(migrateResult.migrationsExecuted).isZero();

        demoCandidateSeeder.seedDemoCandidates();
        demoCandidateSeeder.seedDemoCandidates();

        assertThat(countRows("account")).isEqualTo(2);
        assertThat(countRows("preference")).isEqualTo(2);
        assertThat(countRows("career_target")).isEqualTo(2);
        assertThat(countRows("profile_version")).isEqualTo(2);
        assertThat(countRows("profile_project")).isEqualTo(2);
    }

    private Integer countRows(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
