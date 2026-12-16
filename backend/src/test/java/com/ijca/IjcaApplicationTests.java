package com.ijca;

import com.ijca.support.PostgresContainerSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class IjcaApplicationTests extends PostgresContainerSupport {

    @Test
    void contextLoads() {
        // Xác nhận Spring Boot ApplicationContext, Flyway V1 và Hibernate validate khởi động thành công trên PostgreSQL 16.
    }
}
