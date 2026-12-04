package com.industrialguard.entity;

import com.industrialguard.model.SafetyOfficerSeverity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "safety_officers")
public class SafetyOfficer {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 80)
    private String role;

    @Enumerated(EnumType.STRING)
    @Column(name = "minimum_severity", nullable = false, length = 20)
    private SafetyOfficerSeverity minimumSeverity;

    @Column(name = "escalation_order", nullable = false)
    private int escalationOrder;

    @Column(name = "site_id", length = 100)
    private String siteId;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "primary_contact", nullable = false)
    private boolean primaryContact;

    protected SafetyOfficer() {}

    public SafetyOfficer(
            String name, String email, String role, SafetyOfficerSeverity minimumSeverity,
            int escalationOrder, String siteId, boolean enabled, boolean primaryContact) {
        this.name = name;
        this.email = email;
        this.role = role;
        this.minimumSeverity = minimumSeverity;
        this.escalationOrder = escalationOrder;
        this.siteId = siteId;
        this.enabled = enabled;
        this.primaryContact = primaryContact;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public String getRole() { return role; }
    public SafetyOfficerSeverity getMinimumSeverity() { return minimumSeverity; }
    public int getEscalationOrder() { return escalationOrder; }
    public String getSiteId() { return siteId; }
    public boolean isEnabled() { return enabled; }
    public boolean isPrimaryContact() { return primaryContact; }
}
