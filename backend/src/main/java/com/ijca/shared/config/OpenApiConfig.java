package com.ijca.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Cấu hình Springdoc OpenAPI 3.1 và Swagger UI cho môi trường phát triển.
 * Chỉ kích hoạt khi springdoc.api-docs.enabled=true (tắt mặc định ở production).
 *
 * Phân biệt rõ:
 * - Nhóm 01-system-internal: API kỹ thuật đã triển khai (/internal/**).
 * - Nhóm 02-business-api-v1: API nghiệp vụ theo hợp đồng SRS (/api/v1/**), mở dần từ T004+.
 * Không tự tạo endpoint giả để làm đầy Swagger UI.
 */
@Configuration
@ConditionalOnProperty(name = "springdoc.api-docs.enabled", havingValue = "true")
public class OpenApiConfig {

    @Bean
    public OpenAPI ijcaOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("IT Japanese Career Assistant API")
                        .version("0.1.0-T003A")
                        .description("""
                                Tài liệu OpenAPI thực tế của ứng dụng Backend (Spring Boot Modular Monolith).

                                Phân loại API ở giai đoạn T003A:
                                - API kỹ thuật đã triển khai: GET /internal/system-check (và Actuator /actuator/health).
                                - API nghiệp vụ (/api/v1/**): chưa triển khai ở T003A; hợp đồng dự kiến toàn dự án nằm tại docs/ijca/srs/openapi.yaml và sẽ được bổ sung dần theo từng module (identity, career, documents, opportunities, practice, assistant, notifications, operations) từ T004 trở đi.
                                """));
    }

    @Bean
    public GroupedOpenApi systemInternalApiGroup() {
        return GroupedOpenApi.builder()
                .group("01-system-internal")
                .displayName("System Internal (Đã triển khai)")
                .pathsToMatch("/internal/**")
                .build();
    }

    @Bean
    public GroupedOpenApi businessV1ApiGroup() {
        return GroupedOpenApi.builder()
                .group("02-business-api-v1")
                .displayName("Business API v1 (Sẽ mở từ T004+)")
                .pathsToMatch("/api/v1/**")
                .build();
    }
}
