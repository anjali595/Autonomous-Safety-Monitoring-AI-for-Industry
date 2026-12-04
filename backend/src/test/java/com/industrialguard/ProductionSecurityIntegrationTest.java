package com.industrialguard;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.industrialguard.entity.IndustrialSite;
import com.industrialguard.repository.IndustrialSiteRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"production", "test"})
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:production-security;MODE=LEGACY;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true"
})
class ProductionSecurityIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private IndustrialSiteRepository sites;

    @Test
    void requiresKeycloakRolesAndAppliesReadOnlyAndAdminPermissions() throws Exception {
        sites.deleteAll();
        mockMvc.perform(get("/api/v1/sites"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/sites")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_SAFETY_VIEWER"))))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$").isEmpty());

        mockMvc.perform(post("/api/v1/sites")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_SAFETY_VIEWER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Unauthorized Site"}
                                """))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/sites")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_SAFETY_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Authorized Site"}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void allowsTheSiteScopedDeviceEndpointOnlyWithItsGatewayKey() throws Exception {
        sites.deleteAll();
        sites.save(new IndustrialSite("plant-a", "Plant A", null, Instant.now()));

        mockMvc.perform(post("/api/v1/device/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Device-Key", "test-site-key")
                        .content("""
                                {"type":"gas","value":35,"siteId":"plant-a","zone":"Line 1"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/device/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Device-Key", "test-site-key")
                        .content("""
                                {"type":"mq2","value":1320,"siteId":"plant-a","zone":"Line 1"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.unit")
                        .value("ADC counts"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.dataSource")
                        .value("LIVE"));

        mockMvc.perform(post("/api/v1/device/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Device-Key", "test-site-key")
                        .content("""
                                {"type":"gas","value":35,"siteId":"plant-b","zone":"Line 1"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void allowsSafetyOperatorsToSaveAlertRoutingSettings() throws Exception {
        mockMvc.perform(put("/api/v1/safety-settings")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_SAFETY_OPERATOR")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "emailNotificationsEnabled": true,
                                  "officers": [{
                                    "name": "Safety Officer",
                                    "email": "operator@example.com",
                                    "role": "Safety Officer",
                                    "minimumSeverity": "warning",
                                    "escalationOrder": 1,
                                    "enabled": true,
                                    "primaryContact": true
                                  }],
                                  "emergencyContacts": []
                                }
                                """))
                .andExpect(status().isOk());
    }
}
