package com.industrialguard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:sqlite::memory:",
        "spring.datasource.hikari.maximum-pool-size=1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "industrialguard.ml.enabled=false"
})
@AutoConfigureMockMvc
class LocalSqliteStartupTest {
    @Autowired
    private MockMvc mockMvc;

    @Test
    void startsWithTheLocalSqliteProfileAndSeedsDemoSites() throws Exception {
        mockMvc.perform(get("/api/v1/sites"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'plant-a')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.id == 'plant-b')]").isNotEmpty());
    }
}
