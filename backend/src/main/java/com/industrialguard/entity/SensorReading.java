package com.industrialguard.entity;

import com.industrialguard.model.SensorType;
import com.industrialguard.model.DataSource;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "sensor_readings", indexes = @Index(name = "idx_sensor_type_time", columnList = "sensor_type, recorded_at"))
public class SensorReading {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    @Enumerated(EnumType.STRING)
    @Column(name = "sensor_type", nullable = false)
    private SensorType type;
    @Column(name = "reading_value", nullable = false)
    private double value;
    @Column(nullable = false)
    private String unit;
    @Column(nullable = false)
    private String zone;
    @Column(name = "site_id", nullable = false)
    private String siteId;
    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;
    @Enumerated(EnumType.STRING)
    @Column(name = "data_source", nullable = false, columnDefinition = "varchar(16) not null default 'LIVE'")
    private DataSource dataSource = DataSource.LIVE;

    protected SensorReading() {}

    public SensorReading(SensorType type, double value, String unit, String zone, String siteId, Instant recordedAt) {
        this(type, value, unit, zone, siteId, recordedAt, DataSource.LIVE);
    }

    public SensorReading(
            SensorType type, double value, String unit, String zone, String siteId,
            Instant recordedAt, DataSource dataSource) {
        this.type = type;
        this.value = value;
        this.unit = unit;
        this.zone = zone;
        this.siteId = siteId;
        this.recordedAt = recordedAt;
        this.dataSource = dataSource;
    }

    public String getId() { return id; }
    public SensorType getType() { return type; }
    public double getValue() { return value; }
    public String getUnit() { return unit; }
    public String getZone() { return zone; }
    public String getSiteId() { return siteId; }
    public Instant getRecordedAt() { return recordedAt; }
    public DataSource getDataSource() { return dataSource; }
}
