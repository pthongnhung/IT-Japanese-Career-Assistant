package com.ijca.modules.documents;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ijca.support.PostgresContainerSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Xác minh API CV (API-019, AUX-009, AUX-026) mặc định TẮT khi app.api.cvs.enabled=false
 * trước khi hoàn thiện JWT Authentication (T029).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CvApiDisabledByDefaultTest extends PostgresContainerSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void cvEndpointsReturn404WhenDisabledByDefault() throws Exception {
        mockMvc.perform(post("/api/v1/cvs")
                        .header("Idempotency-Key", "t010-disabled-default-key-0001")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/cvs"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/catalog")
                        .param("kind", "CV_TEMPLATE")
                        .param("locale", "vi"))
                .andExpect(status().isNotFound());
    }
}
