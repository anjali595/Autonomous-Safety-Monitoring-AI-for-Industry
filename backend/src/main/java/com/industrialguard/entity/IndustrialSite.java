package com.industrialguard.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "industrial_sites")
public class IndustrialSite {
    @Id
    @Column(name = "site_id", length = 100)
    private String id;

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    @Column(length = 160)
    private String location;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected IndustrialSite() {}

    public IndustrialSite(String id, String name, String location, Instant createdAt) {
        this.id = id;
        this.name = name;
        this.location = location;
        this.createdAt = createdAt;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getLocation() { return location; }
    public Instant getCreatedAt() { return createdAt; }
}
