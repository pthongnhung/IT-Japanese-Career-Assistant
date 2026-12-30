package com.ijca.modules.career;

import static org.assertj.core.api.Assertions.assertThat;

import com.ijca.shared.seed.DemoCandidateSeeder;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Xác nhận khi KHÔNG bật app.seed.demo.enabled trên một container PostgreSQL 16 hoàn toàn rỗng riêng biệt:
 * - Toàn bộ Flyway migration (V1..V7) chạy thành công từ DB rỗng, không phụ thuộc thứ tự chạy test (Linux/Windows CI).
 * - Hibernate ddl-auto=validate pass.
 * - Không nạp bất kỳ tài khoản mẫu nào (an toàn cho production).
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
class CandidateNoSeedTest {

    @Container
    static final PostgreSQLContainer<?> CLEAN_POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("ijca_test_noseed")
                    .withUsername("ijca_noseed")
                    .withPassword("ijca_noseed_password");

    @DynamicPropertySource
    static void configureCleanDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", CLEAN_POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", CLEAN_POSTGRES::getUsername);
        registry.add("spring.datasource.password", CLEAN_POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", CLEAN_POSTGRES::getDriverClassName);
    }

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectProvider<DemoCandidateSeeder> seederProvider;

    @Test
    void migrationSucceedsFromEmptyDatabaseAndDoesNotLoadDemoSeedWhenDisabled() {
        MigrationInfo[] applied = flyway.info().applied();
        assertThat(applied).hasSizeGreaterThanOrEqualTo(7);
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(applied[0].getVersion().getVersion()).isEqualTo("1");
        assertThat(applied[0].getScript()).isEqualTo("V1__init_identity_and_career_schema.sql");
        assertThat(applied[1].getVersion().getVersion()).isEqualTo("2");
        assertThat(applied[1].getScript()).isEqualTo("V2__add_idempotency_record_table.sql");

        assertThat(seederProvider.getIfAvailable()).isNull();

        assertThat(countRows("account")).isZero();
        assertThat(countRows("preference")).isZero();
        assertThat(countRows("career_target")).isZero();
        assertThat(countRows("profile_version")).isZero();
        assertThat(countRows("profile_project")).isZero();
        assertThat(countRows("profile_fact")).isZero();
        assertThat(countRows("idempotency_record")).isZero();
        assertThat(countRows("auth_session")).isZero();
        assertThat(countRows("data_grant")).isZero();
    }

    private Integer countRows(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
