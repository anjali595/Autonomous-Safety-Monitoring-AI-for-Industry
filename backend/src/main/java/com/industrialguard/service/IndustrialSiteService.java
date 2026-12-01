package com.industrialguard.service;

import com.industrialguard.dto.SiteCreateRequest;
import com.industrialguard.dto.SiteResponse;
import com.industrialguard.entity.IndustrialSite;
import com.industrialguard.repository.IndustrialSiteRepository;
import java.text.Normalizer;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import org.springframework.context.event.EventListener;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class IndustrialSiteService {
    private final IndustrialSiteRepository sites;
    private final boolean seedDemoData;

    public IndustrialSiteService(
            IndustrialSiteRepository sites,
            @Value("${industrialguard.sites.seed-demo-data:true}") boolean seedDemoData) {
        this.sites = sites;
        this.seedDemoData = seedDemoData;
    }

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void seedExistingSites() {
        if (!seedDemoData) return;
        seed("plant-a", "Plant A — Main Manufacturing Floor", "Building 1, North Wing");
        seed("plant-b", "Plant B — Assembly & Packaging", "Building 2, South Wing");
    }

    @Transactional(readOnly = true)
    public List<SiteResponse> list() {
        return sites.findAllByOrderByNameAsc().stream().map(this::response).toList();
    }

    @Transactional
    public SiteResponse create(SiteCreateRequest request) {
        String name = request.name().trim();
        if (sites.existsByNameIgnoreCase(name)) {
            throw new IllegalArgumentException("A site with this name already exists");
        }

        String baseId = slug(name);
        String siteId = baseId;
        int suffix = 2;
        while (sites.existsById(siteId)) {
            siteId = baseId + "-" + suffix++;
        }
        String location = request.location() == null || request.location().isBlank()
                ? null : request.location().trim();
        return response(sites.save(new IndustrialSite(siteId, name, location, Instant.now())));
    }

    private void seed(String id, String name, String location) {
        if (!sites.existsById(id)) {
            sites.save(new IndustrialSite(id, name, location, Instant.now()));
        }
    }

    private String slug(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+|-+$)", "");
        if (normalized.isBlank()) normalized = "site";
        return normalized.length() > 90 ? normalized.substring(0, 90).replaceAll("-+$", "") : normalized;
    }

    private SiteResponse response(IndustrialSite site) {
        return new SiteResponse(site.getId(), site.getName(), site.getLocation(), site.getCreatedAt());
    }
}
