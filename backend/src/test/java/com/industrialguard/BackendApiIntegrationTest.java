package com.industrialguard;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.industrialguard.repository.RiskAssessmentRepository;
import com.industrialguard.repository.SafetyAlertRepository;
import com.industrialguard.repository.SafetyIncidentRepository;
import com.industrialguard.repository.SensorReadingRepository;
import com.industrialguard.repository.VisionEventRepository;
import com.industrialguard.service.DemoDataImportService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BackendApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private SensorReadingRepository sensorReadings;

    @Autowired
    private DemoDataImportService demoDataImports;

    @Autowired
    private VisionEventRepository visionEvents;

    @Autowired
    private RiskAssessmentRepository riskAssessments;

    @Autowired
    private SafetyAlertRepository alerts;

    @Autowired
    private SafetyIncidentRepository incidents;

    @BeforeEach
    void clearDatabase() {
        incidents.deleteAll();
        alerts.deleteAll();
        riskAssessments.deleteAll();
        visionEvents.deleteAll();
        sensorReadings.deleteAll();
    }

    @Test
    void ingestsSensorReadingsAndReturnsPersistedRiskAndAlerts() throws Exception {
        mockMvc.perform(post("/api/v1/sensors/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "gas",
                                  "value": 82,
                                  "siteId": "plant-a",
                                  "zone": "Zone C — Chemical Storage",
                                  "dataSource": "DEMO"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("gas"))
                .andExpect(jsonPath("$.value").value(82))
                .andExpect(jsonPath("$.dataSource").value("LIVE"));

        mockMvc.perform(get("/api/v1/sensors/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gas.current").value(82))
                .andExpect(jsonPath("$.gas.dataSource").value("LIVE"))
                .andExpect(jsonPath("$.gas.status").value("critical"));

        mockMvc.perform(get("/api/v1/risk/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CRITICAL"));

        MvcResult activeAlertResult = mockMvc.perform(get("/api/v1/alerts").param("status", "active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sourceType").value("sensor"))
                .andExpect(jsonPath("$[0].severity").value("critical"))
                .andReturn();

        String alertId = objectMapper.readTree(activeAlertResult.getResponse().getContentAsString())
                .get(0).get("id").asText();
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/v1/alerts/{id}/acknowledge", alertId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("acknowledged"));
    }

    @Test
    void acceptsLiveGatewayReadingsOnlyWithTheSiteScopedDeviceKey() throws Exception {
        mockMvc.perform(post("/api/v1/device/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Device-Key", "wrong-key")
                        .content("""
                                {"type":"temperature","value":42,"siteId":"plant-a","zone":"Line 1"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/device/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Device-Key", "test-site-key")
                        .content("""
                                {
                                  "type":"temperature",
                                  "value":42,
                                  "siteId":"plant-a",
                                  "zone":"Line 1",
                                  "dataSource":"DEMO"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataSource").value("LIVE"));

        mockMvc.perform(post("/api/v1/device/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Device-Key", "test-site-key")
                        .content("""
                                {"type":"gas","value":10,"siteId":"plant-b","zone":"Line 2"}
                                """))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/sensors/latest").param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temperature.online").value(true));
    }

    @Test
    void storesMq2AdcReadingsAsLiveWithoutTreatingRawCountsAsGasPpm() throws Exception {
        mockMvc.perform(post("/api/v1/sensors/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"mq2","value":2048,"siteId":"plant-a","zone":"Zone C"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("mq2"))
                .andExpect(jsonPath("$.unit").value("ADC counts"))
                .andExpect(jsonPath("$.dataSource").value("LIVE"));

        mockMvc.perform(get("/api/v1/sensors/latest").param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mq2.current").value(2048))
                .andExpect(jsonPath("$.mq2.status").value("safe"))
                .andExpect(jsonPath("$.mq2.online").value(true));

        mockMvc.perform(post("/api/v1/sensors/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"mq2","value":4096,"siteId":"plant-a","zone":"Zone C"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void importsCsvDemoReadingsAndFeedsTheExistingDashboardRiskAndAlertWorkflow() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "shift.csv", "text/csv",
                ("type,value,siteId,zone\n"
                        + "temperature,38,plant-a,Zone A\n"
                        + "gas,82,plant-a,Zone C\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/v1/sensors/readings/import").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(2))
                .andExpect(jsonPath("$.dataSource").value("DEMO"))
                .andExpect(jsonPath("$.readings[0].dataSource").value("DEMO"));

        mockMvc.perform(get("/api/v1/sensors/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gas.current").value(82))
                .andExpect(jsonPath("$.gas.dataSource").value("DEMO"))
                .andExpect(jsonPath("$.gas.online").value(false));
        mockMvc.perform(get("/api/v1/risk/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CRITICAL"));
        mockMvc.perform(get("/api/v1/alerts").param("source", "sensor"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sourceType").value("sensor"));
    }

    @Test
    void importsJsonDemoReadingsAndValidatesTheWholeBatchBeforeSaving() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file", "readings.json", "application/json",
                """
                        {"readings":[
                          {"type":"humidity","value":70},
                          {"type":"smoke","value":18,"zone":"Welding"}
                        ]}
                        """.getBytes(java.nio.charset.StandardCharsets.UTF_8));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/v1/sensors/readings/import").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(2));
        assertEquals(2, sensorReadings.findAll().size());
        sensorReadings.findAll().forEach(reading ->
                assertEquals(com.industrialguard.model.DataSource.DEMO, reading.getDataSource()));

        MockMultipartFile invalidFile = new MockMultipartFile(
                "file", "invalid.csv", "text/csv",
                "type,value\nhumidity,65\nsmoke,150\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/v1/sensors/readings/import").file(invalidFile))
                .andExpect(status().isBadRequest());
        assertEquals(2, sensorReadings.findAll().size());
    }

    @Test
    void parsesCsvAndJsonModelFeatureRows() {
        String header = "Temperature[C],Humidity[%],TVOC[ppb],eCO2[ppm],Raw H2,Raw Ethanol,"
                + "Pressure[hPa],PM1.0,PM2.5,NC0.5,NC1.0,NC2.5";
        String values = "25,50,200,400,13000,19000,939,1.2,2.4,8.2,1.5,0.3";
        MockMultipartFile csv = new MockMultipartFile(
                "file", "features.csv", "text/csv", (header + "\n" + values + "\n").getBytes());
        var csvRows = demoDataImports.parseModelFeatures(csv);
        assertEquals(1, csvRows.size());
        assertEquals(12, csvRows.get(0).size());
        assertEquals(25.0, csvRows.get(0).get("Temperature[C]"));

        MockMultipartFile json = new MockMultipartFile(
                "file", "features.json", "application/json",
                ("[{\"features\":{\"Temperature[C]\":25,\"Humidity[%]\":50}}]").getBytes());
        var jsonRows = demoDataImports.parseModelFeatures(json);
        assertEquals(1, jsonRows.size());
        assertEquals(25.0, jsonRows.get(0).get("Temperature[C]"));
    }

    @Test
    void createsNamedSitesAndReturnsTheLegacySites() throws Exception {
        mockMvc.perform(get("/api/v1/sites"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == 'plant-a')].name").value("Plant A — Main Manufacturing Floor"))
                .andExpect(jsonPath("$[?(@.id == 'plant-b')].name").value("Plant B — Assembly & Packaging"));

        mockMvc.perform(post("/api/v1/sites")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"North Warehouse","location":"Building 4"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("north-warehouse"))
                .andExpect(jsonPath("$.name").value("North Warehouse"))
                .andExpect(jsonPath("$.location").value("Building 4"));
    }

    @Test
    void keepsReadingsRiskAndAlertsScopedToEachSiteAndDemoSensorsOffline() throws Exception {
        mockMvc.perform(post("/api/v1/sensors/readings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"type":"temperature","value":24,"siteId":"plant-a","zone":"Line A"}
                                """))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/sensors/readings/demo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"type":"gas","value":95,"siteId":"plant-b","zone":"Packaging"}]
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.readings[0].dataSource").value("DEMO"));

        mockMvc.perform(get("/api/v1/sensors/latest").param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.temperature.online").value(true))
                .andExpect(jsonPath("$.gas").doesNotExist());
        mockMvc.perform(get("/api/v1/sensors/latest").param("siteId", "plant-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gas.current").value(95))
                .andExpect(jsonPath("$.gas.online").value(false))
                .andExpect(jsonPath("$.temperature").doesNotExist());

        mockMvc.perform(get("/api/v1/risk/current").param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("SAFE"));
        mockMvc.perform(get("/api/v1/risk/current").param("siteId", "plant-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CRITICAL"));
        mockMvc.perform(get("/api/v1/alerts").param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
        mockMvc.perform(get("/api/v1/alerts").param("siteId", "plant-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].siteId").value("plant-b"));
        mockMvc.perform(get("/api/v1/analytics").param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zoneHotspots").isEmpty());
        mockMvc.perform(get("/api/v1/analytics").param("siteId", "plant-b"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.zoneHotspots[0].zone").value("Packaging"));
    }

    @Test
    void acceptsVisionPipelineEventsAndFusesThemIntoRisk() throws Exception {
        mockMvc.perform(post("/api/v1/vision/events")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "eventType": "ppe_detection",
                                  "className": "no-helmet",
                                  "confidence": 0.91,
                                  "violation": true,
                                  "cameraId": "CAM-03",
                                  "zone": "Zone A — Assembly Line",
                                  "siteId": "plant-a"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.className").value("no-helmet"))
                .andExpect(jsonPath("$.violation").value(true));

        mockMvc.perform(get("/api/v1/vision/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cameraId").value("CAM-03"));

        mockMvc.perform(get("/api/v1/risk/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CRITICAL"));

        mockMvc.perform(get("/api/v1/alerts").param("source", "vision"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].sourceType").value("vision"));
    }

    @Test
    void persistsBrowserVisionPredictionBatchesAndFusesViolationsIntoRisk() throws Exception {
        mockMvc.perform(post("/api/v1/vision/events/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  {
                                    "eventType": "ppe_detection",
                                    "className": "no-helmet",
                                    "confidence": 0.91,
                                    "violation": true,
                                    "cameraId": "CAM-03",
                                    "zone": "Zone A",
                                    "siteId": "plant-a"
                                  },
                                  {
                                    "eventType": "ppe_detection",
                                    "className": "helmet",
                                    "confidence": 0.88,
                                    "violation": false,
                                    "cameraId": "CAM-03",
                                    "zone": "Zone A",
                                    "siteId": "plant-a"
                                  }
                                ]
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].className").value("no-helmet"))
                .andExpect(jsonPath("$[0].violation").value(true))
                .andExpect(jsonPath("$[1].className").value("helmet"));

        mockMvc.perform(get("/api/v1/vision/events").param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/v1/risk/current").param("siteId", "plant-a"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("CRITICAL"));
    }

    @Test
    void rejectsEmptyBrowserVisionPredictionBatches() throws Exception {
        mockMvc.perform(post("/api/v1/vision/events/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void reportsBothModelAdaptersAndRejectsImageInferenceWhenMlIsDisabled() throws Exception {
        mockMvc.perform(get("/api/v1/ml/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.visionEnabled").value(false))
                .andExpect(jsonPath("$.visionModel").value("best.pt"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/v1/vision/predictions")
                        .file(new MockMultipartFile("image", "sample.jpg", "image/jpeg", new byte[] {1}))
                        .param("cameraId", "CAM-03")
                        .param("zone", "Zone A")
                        .param("siteId", "plant-a"))
                .andExpect(status().isServiceUnavailable());

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .multipart("/api/v1/vision/predictions")
                        .file(new MockMultipartFile("video", "sample.mp4", "video/mp4", new byte[] {1}))
                        .param("cameraId", "CAM-03")
                        .param("zone", "Zone A")
                        .param("siteId", "plant-a"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void supportsIncidentAssignmentNotesResolutionAndFiltering() throws Exception {
        MvcResult createdIncident = mockMvc.perform(post("/api/v1/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "type": "PPE Violation",
                                  "severity": "warning",
                                  "siteId": "plant-a",
                                  "zone": "Zone A — Assembly Line",
                                  "description": "A detection reported missing head protection."
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("open"))
                .andReturn();
        String incidentId = objectMapper.readTree(createdIncident.getResponse().getContentAsString())
                .get("id").asText();

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/v1/incidents/{id}/assign", incidentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"assignedTo":"Safety Officer"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("assigned"))
                .andExpect(jsonPath("$.assignedTo").value("Safety Officer"));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .post("/api/v1/incidents/{id}/notes", incidentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"author":"Safety Officer","text":"Area inspected."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notes[0].text").value("Area inspected."));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/v1/incidents/{id}/status", incidentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"resolved"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("resolved"));

        mockMvc.perform(get("/api/v1/incidents").param("status", "resolved"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(incidentId));

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .patch("/api/v1/incidents/{id}/status", incidentId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"status":"open"}
                                """))
                .andExpect(status().isBadRequest());
    }
}
