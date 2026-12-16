package com.ijca.support;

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
}
