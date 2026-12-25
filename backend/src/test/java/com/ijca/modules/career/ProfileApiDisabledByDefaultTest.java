package com.ijca.modules.career;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
 * Xác nhận trước khi có JWT Authentication (T029), các endpoint GET/PUT /api/v1/me/profile
 * mặc định KHÔNG được mở công khai (app.api.profile.enabled=false).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProfileApiDisabledByDefaultTest extends PostgresContainerSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void profileEndpointsShouldNotBePubliclyExposedByDefaultBeforeT029() throws Exception {
        mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "sections": [],
                                  "confirmedIds": []
                                }
                                """))
                .andExpect(status().isNotFound());
    }
}
