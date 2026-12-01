package com.industrialguard.controller;

import com.industrialguard.dto.SiteCreateRequest;
import com.industrialguard.dto.SiteResponse;
import com.industrialguard.service.IndustrialSiteService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sites")
public class IndustrialSiteController {
    private final IndustrialSiteService sites;

    public IndustrialSiteController(IndustrialSiteService sites) {
        this.sites = sites;
    }

    @GetMapping
    public List<SiteResponse> list() {
        return sites.list();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SiteResponse create(@Valid @RequestBody SiteCreateRequest request) {
        return sites.create(request);
    }
}
