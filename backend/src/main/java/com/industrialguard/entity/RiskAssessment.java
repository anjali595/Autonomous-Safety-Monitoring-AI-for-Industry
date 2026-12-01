package com.industrialguard.entity;

import com.industrialguard.model.RiskLevel;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "risk_assessments", indexes = @Index(name = "idx_risk_time", columnList = "assessed_at"))
public class RiskAssessment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;
    @Column(nullable = false)
    private int score;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RiskLevel state;
    @Column(name = "site_id")
    private String siteId;
    @Column(nullable = false, length = 2000)
    private String explanation;
    @Column(name = "contributing_json", nullable = false, length = 4000)
    private String contributingJson;
    @Column(name = "assessed_at", nullable = false)
    private Instant assessedAt;

    protected RiskAssessment() {}

    public RiskAssessment(int score, RiskLevel state, String explanation, String contributingJson, Instant assessedAt) {
        this(score, state, explanation, contributingJson, assessedAt, null);
    }

    public RiskAssessment(
            int score, RiskLevel state, String explanation, String contributingJson, Instant assessedAt, String siteId) {
        this.score = score;
        this.state = state;
        this.siteId = siteId;
        this.explanation = explanation;
        this.contributingJson = contributingJson;
        this.assessedAt = assessedAt;
    }

    public String getId() { return id; }
    public int getScore() { return score; }
    public RiskLevel getState() { return state; }
    public String getSiteId() { return siteId; }
    public String getExplanation() { return explanation; }
    public String getContributingJson() { return contributingJson; }
    public Instant getAssessedAt() { return assessedAt; }
}
