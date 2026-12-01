package com.industrialguard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "sensor_model_predictions")
public class SensorModelPrediction {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(name = "site_id", nullable = false)
    private String siteId;

    @Column(name = "prediction_label", nullable = false, length = 100)
    private String prediction;

    @Column(name = "target_name", length = 160)
    private String targetName;

    @Column(name = "probabilities_json", nullable = false, length = 2000)
    private String probabilitiesJson;

    @Column(name = "features_json", nullable = false, length = 4000)
    private String featuresJson;

    @Column(name = "predicted_at", nullable = false)
    private Instant predictedAt;

    protected SensorModelPrediction() {}

    public SensorModelPrediction(
            String siteId, String prediction, String targetName, String probabilitiesJson,
            String featuresJson, Instant predictedAt) {
        this.siteId = siteId;
        this.prediction = prediction;
        this.targetName = targetName;
        this.probabilitiesJson = probabilitiesJson;
        this.featuresJson = featuresJson;
        this.predictedAt = predictedAt;
    }

    public String getId() { return id; }
    public String getSiteId() { return siteId; }
    public String getPrediction() { return prediction; }
    public String getTargetName() { return targetName; }
    public String getProbabilitiesJson() { return probabilitiesJson; }
    public String getFeaturesJson() { return featuresJson; }
    public Instant getPredictedAt() { return predictedAt; }
}
