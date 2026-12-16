package com.ijca.modules.identity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ijca.support.PostgresContainerSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Xác nhận trước khi có JWT Authentication (T029), endpoint /api/v1/me/preferences
 * mặc định KHÔNG được mở công khai (app.api.preferences.enabled=false).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PreferenceApiDisabledByDefaultTest extends PostgresContainerSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void preferencesEndpointShouldNotBePubliclyExposedByDefaultBeforeT029() throws Exception {
        mockMvc.perform(get("/api/v1/me/preferences"))
                .andExpect(status().isNotFound());
    }
}
