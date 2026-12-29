package com.ijca.modules.opportunities;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ijca.support.PostgresContainerSupport;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Xác nhận trước khi có JWT Authentication (T029) và dịch vụ ai_job dùng chung,
 * các endpoint POST /api/v1/job-descriptions và GET /api/v1/jobs/{id}
 * mặc định KHÔNG được mở công khai (app.api.job-descriptions.enabled=false).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JobDescriptionApiDisabledByDefaultTest extends PostgresContainerSupport {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void jobDescriptionEndpointsShouldNotBePubliclyExposedByDefaultBeforeT029() throws Exception {
        mockMvc.perform(post("/api/v1/job-descriptions")
                        .header("Idempotency-Key", "t007-disabled-default-01")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "text": "バックエンド開発インターンを募集します。Javaの基礎知識は必須です。Spring Bootと日本語能力試験N2以上を歓迎します。",
                                  "taskLang": "ja",
                                  "feedbackLang": "vi"
                                }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/jobs/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/job-descriptions/" + UUID.randomUUID() + "/requirements")
                        .header("Idempotency-Key", "t008-disabled-default-02")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "requirements": []
                                }
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/job-descriptions/" + UUID.randomUUID() + "/matches")
                        .header("Idempotency-Key", "t009-disabled-default-03")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "profileVersionId": "00000000-0000-4000-8000-000000000001",
                                  "targetId": "00000000-0000-4000-8000-000000000002",
                                  "requirements": []
                                }
                                """))
                .andExpect(status().isNotFound());
    }
}
