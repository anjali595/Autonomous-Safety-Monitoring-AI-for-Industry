package com.industrialguard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@AutoConfigureMockMvc
@ActiveProfiles("vercel-demo")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "CORS_ALLOWED_ORIGINS=http://localhost:5173",
        "industrialguard.auth.jwt-secret=test-only-secret-with-at-least-32-bytes",
        "spring.datasource.url=jdbc:h2:mem:vercel-demo-integration;MODE=LEGACY;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=none",
        "industrialguard.sites.seed-demo-data=false"
})
class VercelDemoProfileIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void servesSeededSitesWithoutAnExternalDatabase() throws Exception {
        String email = "profile-" + UUID.randomUUID() + "@example.com";
        MvcResult registration = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("name", "Profile Test", "email", email, "password", "StrongPassword123!",
                                        "staffCode", "FUTURE2026"))))
                .andExpect(status().isCreated())
                .andReturn();
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("email", email, "password", "StrongPassword123!"))))
                .andExpect(status().isOk());

        JsonNode response = objectMapper.readTree(registration.getResponse().getContentAsString());
        String token = response.path("accessToken").asText();

        mockMvc.perform(get("/api/v1/sites").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'plant-a')]").exists());
    }

    @Test
    void storesBrowserModelPredictionsInSiteHistory() throws Exception {
        String email = "predictions-" + UUID.randomUUID() + "@example.com";
        MvcResult registration = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("name", "Prediction Test", "email", email, "password", "StrongPassword123!",
                                        "staffCode", "FUTURE2026"))))
                .andExpect(status().isCreated())
                .andReturn();
        String token = objectMapper.readTree(registration.getResponse().getContentAsString())
                .path("accessToken").asText();
        Map<String, Object> prediction = Map.of(
                "prediction", "1",
                "targetName", "Fire Alarm",
                "probabilities", Map.of("0", 0.1, "1", 0.9),
                "features", Map.of("Temperature[C]", 30.0));

        mockMvc.perform(post("/api/v1/ml/sensor-predictions/browser")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                Map.of("siteId", "plant-a", "predictions", List.of(prediction)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].prediction").value("1"))
                .andExpect(jsonPath("$[0].features").exists());

        mockMvc.perform(get("/api/v1/ml/sensor-predictions/history")
                        .header("Authorization", "Bearer " + token)
                        .param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].targetName").value("Fire Alarm"));

        mockMvc.perform(get("/api/v1/risk/current")
                        .header("Authorization", "Bearer " + token)
                        .param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CRITICAL"));
        mockMvc.perform(get("/api/v1/alerts")
                        .header("Authorization", "Bearer " + token)
                        .param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sourceType").value("risk"))
                .andExpect(jsonPath("$[0].severity").value("critical"));
    }
}
