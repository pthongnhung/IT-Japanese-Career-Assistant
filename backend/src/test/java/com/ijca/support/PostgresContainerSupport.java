package com.ijca.support;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Container PostgreSQL 16 dùng chung cho các bài test chạy ở chế độ mặc định (không bật demo seed).
 * Không đụng vào PostgreSQL local (docker-compose) hay Docker volume ijca_postgres_data.
 */
public abstract class PostgresContainerSupport {

    protected static final PostgreSQLContainer<?> POSTGRES =
            new PostgreSQLContainer<>("postgres:16-alpine")
                    .withDatabaseName("ijca_test_clean")
                    .withUsername("ijca_test")
                    .withPassword("ijca_test_password");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void configureDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.datasource.driver-class-name", POSTGRES::getDriverClassName);
    }

    /**
     * Khóa an toàn trước mọi thao tác TRUNCATE trong test:
     * Xác minh trực tiếp JDBC URL, cổng ánh xạ Testcontainers, tên database và user đang kết nối
     * khớp 100% với container Testcontainers riêng của bộ test; dừng ngay nếu rơi về ijca_db local.
     */
    protected void assertConnectedToIsolatedTestContainer(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        if (!POSTGRES.isRunning()) {
            throw new IllegalStateException("SAFETY ABORT: Testcontainers PostgreSQL container is not running");
        }
        String expectedJdbcUrl = POSTGRES.getJdbcUrl();
        int expectedMappedPort = POSTGRES.getFirstMappedPort();
        String expectedDatabase = POSTGRES.getDatabaseName();
        String expectedUsername = POSTGRES.getUsername();

        String actualJdbcUrl;
        try (Connection connection = dataSource.getConnection()) {
            actualJdbcUrl = connection.getMetaData().getURL();
        } catch (SQLException ex) {
            throw new IllegalStateException("SAFETY ABORT: Unable to inspect DataSource metadata before cleanup", ex);
        }

        String actualDatabase = jdbcTemplate.queryForObject("SELECT current_database()", String.class);
        String actualUsername = jdbcTemplate.queryForObject("SELECT current_user", String.class);

        boolean matchesContainer = actualJdbcUrl != null
                && actualJdbcUrl.startsWith(expectedJdbcUrl)
                && actualJdbcUrl.contains(":" + expectedMappedPort + "/" + expectedDatabase)
                && expectedDatabase.equals(actualDatabase)
                && expectedUsername.equals(actualUsername)
                && !"ijca_db".equalsIgnoreCase(actualDatabase)
                && !"ijca_user".equalsIgnoreCase(actualUsername);

        if (!matchesContainer) {
            throw new IllegalStateException(String.format(
                    "SAFETY ABORT: Refusing to truncate non-Testcontainers database! actualUrl=%s, actualDb=%s, actualUser=%s, expectedUrl=%s",
                    actualJdbcUrl, actualDatabase, actualUsername, expectedJdbcUrl
            ));
        }
    }
}
