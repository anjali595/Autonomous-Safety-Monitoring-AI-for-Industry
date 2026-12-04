package com.industrialguard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "emergency_contacts")
public class EmergencyContact {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 60)
    private String category;

    @Column(nullable = false, length = 32)
    private String phone;

    @Column(length = 500)
    private String notes;

    @Column(name = "site_id", length = 100)
    private String siteId;

    @Column(nullable = false)
    private boolean enabled;

    protected EmergencyContact() {}

    public EmergencyContact(String name, String category, String phone, String notes, String siteId, boolean enabled) {
        this.name = name;
        this.category = category;
        this.phone = phone;
        this.notes = notes;
        this.siteId = siteId;
        this.enabled = enabled;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getCategory() { return category; }
    public String getPhone() { return phone; }
    public String getNotes() { return notes; }
    public String getSiteId() { return siteId; }
    public boolean isEnabled() { return enabled; }
}
