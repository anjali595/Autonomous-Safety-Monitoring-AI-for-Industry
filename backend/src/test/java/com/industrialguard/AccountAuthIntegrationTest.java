package com.industrialguard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@AutoConfigureMockMvc
@ActiveProfiles("vercel-demo")
@SpringBootTest(properties = {
        "industrialguard.auth.jwt-secret=test-only-secret-with-at-least-32-bytes"
})
class AccountAuthIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void registersSignsInAndProtectsApiWithIssuedToken() throws Exception {
        String email = "account-" + UUID.randomUUID() + "@example.com";
        String password = "StrongPassword123!";
        String registerBody = objectMapper.writeValueAsString(
                Map.of("name", "Test User", "email", email, "password", password, "staffCode", "FUTURE2026"));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "name", "Test User", "email", email, "password", password, "staffCode", "incorrect"))))
                .andExpect(status().isBadRequest());

        MvcResult registration = mockMvc.perform(post("/api/v1/auth/register")
                        .header(HttpHeaders.ORIGIN, "https://industrialguardai-mini.vercel.app")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isCreated())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                        .header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN,
                                "https://industrialguardai-mini.vercel.app"))
                .andExpect(jsonPath("$.user.email").value(email))
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andReturn();
        JsonNode registered = objectMapper.readTree(registration.getResponse().getContentAsString());
        String token = registered.path("accessToken").asText();

        mockMvc.perform(get("/api/v1/sites"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/sites").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/safety-settings").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.officers[0].email").value("abloq1112024@gmail.com"))
                .andExpect(jsonPath("$.emergencyContacts.length()").value(3));
        String safetySettings = objectMapper.writeValueAsString(Map.of(
                "emailNotificationsEnabled", false,
                "officers", java.util.List.of(Map.of(
                        "name", "Primary Safety Officer",
                        "email", "safety-test@example.com",
                        "role", "Safety Officer",
                        "minimumSeverity", "warning",
                        "escalationOrder", 1,
                        "siteId", "",
                        "enabled", true,
                        "primaryContact", true)),
                "emergencyContacts", java.util.List.of(Map.of(
                        "name", "Plant Emergency Desk",
                        "category", "Emergency",
                        "phone", "112",
                        "notes", "Verified local contact",
                        "siteId", "",
                        "enabled", true))));
        mockMvc.perform(put("/api/v1/safety-settings")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(safetySettings))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailNotificationsEnabled").value(false))
                .andExpect(jsonPath("$.officers[0].email").value("safety-test@example.com"));
        mockMvc.perform(get("/api/v1/safety-settings").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailNotificationsEnabled").value(false))
                .andExpect(jsonPath("$.emergencyContacts[0].name").value("Plant Emergency Desk"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.name").value("Test User"));
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("email", email, "password", "incorrect"))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody))
                .andExpect(status().isConflict());
    }
}
