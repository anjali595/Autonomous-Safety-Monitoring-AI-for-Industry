package com.industrialguard.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.industrialguard.dto.SensorReadingRequest;
import com.industrialguard.dto.SensorReadingResponse;
import com.industrialguard.model.DataSource;
import com.industrialguard.model.SensorType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class DemoDataImportService {
    private static final int MAX_FILE_BYTES = 2 * 1024 * 1024;
    private static final int MAX_ROWS = 500;
    private final ObjectMapper objectMapper;
    private final SensorService sensors;

    public DemoDataImportService(ObjectMapper objectMapper, SensorService sensors) {
        this.objectMapper = objectMapper;
        this.sensors = sensors;
    }

    public List<SensorReadingResponse> importSensorReadings(MultipartFile file, String selectedSiteId) {
        String defaultSiteId = selectedSiteId == null || selectedSiteId.isBlank() ? "plant-a" : selectedSiteId.trim();
        List<SensorReadingRequest> readings = "csv".equals(extension(file))
                ? parseSensorCsv(readText(file), defaultSiteId, selectedSiteId != null)
                : parseSensorJson(file, defaultSiteId, selectedSiteId != null);
        return sensors.ingestDemo(readings);
    }

    public List<Map<String, Double>> parseModelFeatures(MultipartFile file) {
        List<Map<String, Double>> records = "csv".equals(extension(file))
                ? parseFeatureCsv(readText(file))
                : parseFeatureJson(file);
        if (records.isEmpty()) throw new IllegalArgumentException("The file contains no model input rows");
        if (records.size() > 100) throw new IllegalArgumentException("A maximum of 100 model rows can be predicted at once");
        return records;
    }

    private List<SensorReadingRequest> parseSensorCsv(String input, String defaultSiteId, boolean enforceSite) {
        List<List<String>> rows = CsvFileParser.parse(input);
        if (rows.size() < 2) throw new IllegalArgumentException("CSV must contain a header and at least one reading");
        List<String> header = normalizeHeaders(rows.get(0));
        int typeColumn = requiredColumn(header, "type");
        int valueColumn = requiredColumn(header, "value");
        int siteColumn = header.indexOf("siteid");
        int zoneColumn = header.indexOf("zone");
        int timeColumn = header.indexOf("recordedat");
        List<SensorReadingRequest> result = new ArrayList<>();

        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            if (row.size() != header.size()) {
                throw new IllegalArgumentException("CSV row " + (i + 1) + " has " + row.size()
                        + " columns; expected " + header.size());
            }
            result.add(sensorReading(
                    row.get(typeColumn), row.get(valueColumn), optional(row, siteColumn),
                    optional(row, zoneColumn), optional(row, timeColumn), defaultSiteId, enforceSite, i + 1));
        }
        return result;
    }

    private List<SensorReadingRequest> parseSensorJson(MultipartFile file, String defaultSiteId, boolean enforceSite) {
        JsonNode root = parseJson(file);
        JsonNode rows = root.isArray() ? root : root.path("readings");
        if (!rows.isArray()) {
            throw new IllegalArgumentException("JSON must be an array of readings or an object with a readings array");
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("The JSON file contains no readings");
        if (rows.size() > MAX_ROWS) throw new IllegalArgumentException("A maximum of 500 readings can be imported at once");
        List<SensorReadingRequest> result = new ArrayList<>();

        for (int i = 0; i < rows.size(); i++) {
            JsonNode row = rows.get(i);
            if (!row.isObject()) throw new IllegalArgumentException("JSON reading " + (i + 1) + " must be an object");
            JsonNode type = row.get("type");
            JsonNode value = row.get("value");
            if (type == null || !type.isTextual() || value == null || !value.isNumber()) {
                throw new IllegalArgumentException("JSON reading " + (i + 1) + " requires a sensor type and numeric value");
            }
            result.add(sensorReading(type.asText(), value.asText(), text(row, "siteId"),
                    text(row, "zone"), text(row, "recordedAt"), defaultSiteId, enforceSite, i + 1));
        }
        return result;
    }

    private List<Map<String, Double>> parseFeatureCsv(String input) {
        List<List<String>> rows = CsvFileParser.parse(input);
        if (rows.size() < 2) throw new IllegalArgumentException("CSV must contain model feature headers and at least one row");
        List<String> headers = rows.get(0).stream().map(String::trim).toList();
        if (headers.stream().anyMatch(String::isBlank) || headers.stream().distinct().count() != headers.size()) {
            throw new IllegalArgumentException("CSV model feature names must be non-empty and unique");
        }
        List<Map<String, Double>> features = new ArrayList<>();
        for (int i = 1; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            if (row.size() != headers.size()) {
                throw new IllegalArgumentException("CSV row " + (i + 1) + " does not match the model feature header");
            }
            Map<String, Double> values = new LinkedHashMap<>();
            for (int column = 0; column < headers.size(); column++) {
                values.put(headers.get(column), parseFiniteDouble(row.get(column), headers.get(column), i + 1));
            }
            features.add(values);
        }
        return features;
    }

    private List<Map<String, Double>> parseFeatureJson(MultipartFile file) {
        JsonNode root = parseJson(file);
        JsonNode rows = root.isArray() ? root : root.path("records");
        if (!rows.isArray()) {
            throw new IllegalArgumentException("JSON must be an array of feature rows or an object with a records array");
        }
        if (rows.isEmpty()) throw new IllegalArgumentException("The JSON file contains no model rows");
        if (rows.size() > 100) throw new IllegalArgumentException("A maximum of 100 model rows can be predicted at once");
        List<Map<String, Double>> features = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            JsonNode row = rows.get(i);
            JsonNode values = row.has("features") ? row.get("features") : row;
            if (!values.isObject()) throw new IllegalArgumentException("Model row " + (i + 1) + " must contain a features object");
            Map<String, Double> record = new LinkedHashMap<>();
            var iterator = values.fields();
            while (iterator.hasNext()) {
                var entry = iterator.next();
                JsonNode value = entry.getValue();
                if (!value.isNumber() || !Double.isFinite(value.doubleValue())) {
                    throw new IllegalArgumentException("Model feature " + entry.getKey()
                            + " in row " + (i + 1) + " must be a finite number");
                }
                record.put(entry.getKey(), value.doubleValue());
            }
            features.add(record);
        }
        return features;
    }

    private SensorReadingRequest sensorReading(
            String type, String value, String site, String zone, String timestamp,
            String defaultSiteId, boolean enforceSite, int row) {
        SensorType sensorType;
        try {
            sensorType = SensorType.valueOf(type.trim().toLowerCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unsupported sensor type in row " + row
                    + ": " + type + ". Use temperature, humidity, gas, or smoke");
        }

        double measurement = parseFiniteDouble(value, "value", row);
        Instant recordedAt = null;
        if (timestamp != null && !timestamp.isBlank()) {
            try {
                recordedAt = Instant.parse(timestamp);
            } catch (RuntimeException exception) {
                throw new IllegalArgumentException("Invalid ISO-8601 recordedAt in row " + row);
            }
        }
        if (enforceSite && site != null && !site.isBlank() && !site.trim().equals(defaultSiteId)) {
            throw new IllegalArgumentException("CSV/JSON siteId in row " + row
                    + " does not match the currently selected site");
        }
        return new SensorReadingRequest(sensorType, measurement,
                defaultSiteId,
                zone == null || zone.isBlank() ? SensorRules.defaultZone(sensorType) : zone,
                recordedAt, DataSource.DEMO);
    }

    private JsonNode parseJson(MultipartFile file) {
        requireFile(file);
        try {
            return objectMapper.readTree(file.getInputStream());
        } catch (IOException exception) {
            throw new IllegalArgumentException("The uploaded JSON file could not be parsed");
        }
    }

    private String readText(MultipartFile file) {
        requireFile(file);
        try {
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            return content.startsWith("\uFEFF") ? content.substring(1) : content;
        } catch (IOException exception) {
            throw new IllegalArgumentException("The uploaded file could not be read");
        }
    }

    private String extension(MultipartFile file) {
        requireFile(file);
        String name = file.getOriginalFilename();
        if (name == null || name.lastIndexOf('.') < 0) {
            throw new IllegalArgumentException("Choose a .csv or .json file");
        }
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
        if (!extension.equals("csv") && !extension.equals("json")) {
            throw new IllegalArgumentException("Only CSV and JSON files are supported");
        }
        return extension;
    }

    private void requireFile(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Choose a non-empty file to import");
        if (file.getSize() > MAX_FILE_BYTES) throw new IllegalArgumentException("Data files must not exceed 2 MB");
    }

    private List<String> normalizeHeaders(List<String> headers) {
        List<String> normalized = headers.stream().map(header -> header.trim().toLowerCase(Locale.ROOT)).toList();
        if (normalized.stream().anyMatch(String::isBlank)
                || normalized.stream().distinct().count() != normalized.size()) {
            throw new IllegalArgumentException("CSV column names must be non-empty and unique");
        }
        return normalized;
    }

    private int requiredColumn(List<String> headers, String name) {
        int column = headers.indexOf(name);
        if (column < 0) throw new IllegalArgumentException("CSV is missing required column: " + name);
        return column;
    }

    private String optional(List<String> row, int column) {
        return column < 0 ? null : row.get(column);
    }

    private String text(JsonNode row, String name) {
        JsonNode value = row.get(name);
        if (value == null || value.isNull()) return null;
        if (!value.isTextual()) throw new IllegalArgumentException(name + " must be a string");
        return value.asText();
    }

    private double parseFiniteDouble(String value, String name, int row) {
        try {
            double parsed = Double.parseDouble(value.trim());
            if (!Double.isFinite(parsed)) throw new NumberFormatException();
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Invalid finite number for " + name + " in row " + row);
        }
    }
}
