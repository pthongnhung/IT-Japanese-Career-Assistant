package com.ijca.openapi;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ijca.support.PostgresContainerSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Xác nhận khi bật Springdoc ở môi trường phát triển:
 * - Endpoint xuất OpenAPI 3.1 thực tế hoạt động và chỉ công bố API thực sự đã triển khai.
 * - Swagger UI truy cập được.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "springdoc.api-docs.enabled=true",
        "springdoc.swagger-ui.enabled=true"
})
class OpenApiLocalDocsEnabledTest extends PostgresContainerSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void systemInternalOpenApiGroupShouldExposeOnlyImplementedTechnicalApi() throws Exception {
        mockMvc.perform(get("/v3/api-docs/01-system-internal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").value("3.1.0"))
                .andExpect(jsonPath("$.info.title").value("IT Japanese Career Assistant API"))
                .andExpect(jsonPath("$.paths['/internal/system-check'].get").exists());
    }

    @Test
    void businessV1GroupShouldContainNoFakeEndpointsYet() throws Exception {
        mockMvc.perform(get("/v3/api-docs/02-business-api-v1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").value("3.1.0"))
                .andExpect(jsonPath("$.paths").isEmpty());
    }

    @Test
    void swaggerUiIndexShouldBeAccessibleWhenEnabled() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }
}
