package com.ijca.modules.career;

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
 * Xác nhận trước khi có JWT Authentication (T029), endpoint PUT /api/v1/me/target
 * mặc định KHÔNG được mở công khai (app.api.career-target.enabled=false).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CareerTargetApiDisabledByDefaultTest extends PostgresContainerSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void careerTargetEndpointShouldNotBePubliclyExposedByDefaultBeforeT029() throws Exception {
        mockMvc.perform(put("/api/v1/me/target")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roleCode": "BACKEND",
                                  "level": "INTERN",
                                  "japaneseLevel": "N4",
                                  "goal": "Chuẩn bị phỏng vấn Backend Intern bằng tiếng Nhật."
                                }
                                """))
                .andExpect(status().isNotFound());
    }
}
