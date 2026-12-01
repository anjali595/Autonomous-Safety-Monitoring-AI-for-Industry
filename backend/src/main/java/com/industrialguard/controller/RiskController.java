package com.industrialguard.controller;

import com.industrialguard.dto.RiskResponse;
import com.industrialguard.service.RiskService;
import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/risk")
public class RiskController {
    private final RiskService risk;

    public RiskController(RiskService risk) {
        this.risk = risk;
    }

    @GetMapping("/current")
    public RiskResponse current(@RequestParam(name = "siteId", required = false) String siteId) {
        return risk.current(siteId);
    }

    @GetMapping("/history")
    public List<RiskResponse> history(
            @RequestParam(name = "since") Instant since,
            @RequestParam(name = "siteId", required = false) String siteId) {
        return risk.history(since, siteId);
    }
}
