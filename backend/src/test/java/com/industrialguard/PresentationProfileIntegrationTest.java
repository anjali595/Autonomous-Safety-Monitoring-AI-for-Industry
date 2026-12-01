package com.industrialguard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"presentation", "test"})
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:presentation-demo;MODE=LEGACY;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.flyway.enabled=true",
        "industrialguard.sensor.ingest-keys=plant-a=test-site-key"
})
class PresentationProfileIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void allowsDemoDashboardAccessButKeepsEsp32IngestionSiteKeyProtected() throws Exception {
        mockMvc.perform(get("/api/v1/sites"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'plant-a')]").exists());

        mockMvc.perform(post("/api/v1/device/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"mq2","value":1320,"siteId":"plant-a","zone":"Zone C"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/device/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Device-Key", "test-site-key")
                        .content("""
                                {"type":"mq2","value":1320,"siteId":"plant-a","zone":"Zone C"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("mq2"))
                .andExpect(jsonPath("$.unit").value("ADC counts"))
                .andExpect(jsonPath("$.dataSource").value("LIVE"));
    }
}
