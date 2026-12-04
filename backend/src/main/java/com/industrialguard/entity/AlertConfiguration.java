package com.industrialguard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "alert_configuration")
public class AlertConfiguration {
    public static final String DEFAULT_ID = "default";

    @Id
    @Column(length = 32)
    private String id;

    @Column(name = "email_notifications_enabled", nullable = false)
    private boolean emailNotificationsEnabled;

    protected AlertConfiguration() {}

    public AlertConfiguration(String id, boolean emailNotificationsEnabled) {
        this.id = id;
        this.emailNotificationsEnabled = emailNotificationsEnabled;
    }

    public String getId() { return id; }
    public boolean isEmailNotificationsEnabled() { return emailNotificationsEnabled; }
}
