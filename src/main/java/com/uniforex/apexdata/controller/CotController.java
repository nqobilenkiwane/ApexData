package com.uniforex.apexdata.controller;

import com.uniforex.apexdata.model.dto.CotReportResponse;
import com.uniforex.apexdata.service.CftcService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/cot")
public class CotController {

    private final CftcService cftcService;

    public CotController(CftcService cftcService) {
        this.cftcService = cftcService;
    }

    @GetMapping("/summary")
    public List<CotReportResponse> getSummary() {
        return cftcService.getCotSummary();
    }

    @GetMapping("/history")
    public List<CotReportResponse> getHistory(
            @RequestParam(defaultValue = "XAUUSD") String symbol,
            @RequestParam(defaultValue = "52") int limit
    ) {
        return cftcService.getCotHistory(symbol, Math.min(limit, 156));
    }

    // Trigger manually once after deploy (or wire into your Friday CFTC scheduler.)
    @PostMapping("/sync")
    public ResponseEntity<?> syncCot(@RequestParam(defaultValue = "52") int weeks) {
        cftcService.syncHistoricalCotReports(weeks);
        return ResponseEntity.ok(Map.of("status", "synced", "weeks", String.valueOf(weeks)));
    }
}