package com.industrialguard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
@ActiveProfiles("vercel-demo")
@SpringBootTest(properties = "CORS_ALLOWED_ORIGINS=http://localhost:5173")
class VercelDemoProfileIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void servesSeededSitesWithoutAnExternalDatabase() throws Exception {
        mockMvc.perform(get("/api/v1/sites"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'plant-a')]").exists());
    }
}
