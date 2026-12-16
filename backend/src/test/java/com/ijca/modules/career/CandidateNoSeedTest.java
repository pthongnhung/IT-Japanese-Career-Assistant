package com.ijca.modules.career;

import static org.assertj.core.api.Assertions.assertThat;

import com.ijca.shared.seed.DemoCandidateSeeder;
import com.ijca.support.PostgresContainerSupport;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Xác nhận khi KHÔNG bật app.seed.demo.enabled:
 * - Flyway V1 vẫn chạy thành công từ cơ sở dữ liệu PostgreSQL 16 rỗng.
 * - Hibernate ddl-auto=validate pass.
 * - Không nạp bất kỳ tài khoản mẫu nào (an toàn cho production).
 */
@SpringBootTest
@ActiveProfiles("test")
class CandidateNoSeedTest extends PostgresContainerSupport {

    @Autowired
    private Flyway flyway;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectProvider<DemoCandidateSeeder> seederProvider;

    @Test
    void migrationSucceedsFromEmptyDatabaseAndDoesNotLoadDemoSeedWhenDisabled() {
        MigrationInfo[] applied = flyway.info().applied();
        assertThat(applied).hasSizeGreaterThanOrEqualTo(2);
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
    }

    private Integer countRows(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Integer.class);
    }
}
