package com.industrialguard.dto;

import java.util.List;

public record SensorImportResponse(int imported, String dataSource, List<SensorReadingResponse> readings) {}
