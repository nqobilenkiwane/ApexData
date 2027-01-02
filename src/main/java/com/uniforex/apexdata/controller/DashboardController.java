package com.uniforex.apexdata.controller;

import com.uniforex.apexdata.model.dto.DashboardSummaryResponse;
import com.uniforex.apexdata.model.dto.GoldSummaryResponse;
import com.uniforex.apexdata.model.dto.PairScorecardResponse;
import com.uniforex.apexdata.repository.HistoricalScoreRepository;
import com.uniforex.apexdata.repository.MetricShiftRepository;
import com.uniforex.apexdata.service.DashboardStateService;
import com.uniforex.apexdata.service.PairScoringService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final HistoricalScoreRepository historyRepo;
    private final DashboardStateService stateService;
    private final MetricShiftRepository shiftRepo;
    private final PairScoringService pairScoringService;

    public DashboardController(HistoricalScoreRepository historyRepo,
                               DashboardStateService stateService,
                               MetricShiftRepository shiftRepo,
                               PairScoringService pairScoringService) {
        this.pairScoringService = pairScoringService;
        this.historyRepo = historyRepo;
        this.stateService = stateService;
        this.shiftRepo = shiftRepo;
    }

    @GetMapping("/summary")
    public ResponseEntity<?> getDashboardSummary() {
        try {
            DashboardSummaryResponse summary = stateService.getLatestSummary();
            if (summary == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body("Engine has not completed first cycle yet.");
            }
            return ResponseEntity.ok(summary);
        } catch (Exception e) {
            System.err.println("[CRITICAL ERROR] Failed to fetch summary:");
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/eur")
    public ResponseEntity<?> getEurSummary() {
        try {
            DashboardSummaryResponse eurSummary = stateService.getLatestEurSummary();
            if (eurSummary == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body("EUR engine has not completed first cycle yet.");
            }
            return ResponseEntity.ok(eurSummary);
        } catch (Exception e) {
            System.err.println("[CRITICAL ERROR] Failed to fetch EUR summary:");
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/gbp")
    public ResponseEntity<?> getGbpSummary() {
        try {
            DashboardSummaryResponse gbpSummary = stateService.getLatestGbpSummary();
            if (gbpSummary == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body("GBP engine has not completed first cycle yet.");
            }
            return ResponseEntity.ok(gbpSummary);
        } catch (Exception e) {
            System.err.println("[CRITICAL ERROR] Failed to fetch GBP summary:");
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/gold")
    public ResponseEntity<?> getGoldSummary() {
        try {
            GoldSummaryResponse goldSummary = stateService.getLatestGoldSummary();
            if (goldSummary == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body("Gold engine has not completed first cycle yet.");
            }
            return ResponseEntity.ok(goldSummary);
        } catch (Exception e) {
            System.err.println("[CRITICAL ERROR] Failed to fetch Gold summary:");
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/nasdaq")
    public ResponseEntity<?> getNasdaqSummary() {
        try {
            GoldSummaryResponse nasdaqSummary = stateService.getLatestNasdaqSummary();
            if (nasdaqSummary == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body("Nasdaq engine has not completed first cycle yet.");
            }
            return ResponseEntity.ok(nasdaqSummary);
        } catch (Exception e) {
            System.err.println("[CRITICAL ERROR] Failed to fetch Nasdaq summary:");
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/dow")
    public ResponseEntity<?> getDowSummary() {
        try {
            GoldSummaryResponse dowSummary = stateService.getLatestDowSummary();
            if (dowSummary == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body("US30 engine has not completed first cycle yet.");
            }
            return ResponseEntity.ok(dowSummary);
        } catch (Exception e) {
            System.err.println("[CRITICAL ERROR] Failed to fetch US30 summary:");
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/silver")
    public ResponseEntity<?> getSilverSummary() {
        try {
            GoldSummaryResponse silverSummary = stateService.getLatestSilverSummary();
            if (silverSummary == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body("Silver engine initializing.");
            }
            return ResponseEntity.ok(silverSummary);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/sp500")
    public ResponseEntity<?> getSp500Summary() {
        try {
            GoldSummaryResponse sp500Summary = stateService.getLatestSp500Summary();
            if (sp500Summary == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body("S&P 500 engine has not completed first cycle yet.");
            }
            return ResponseEntity.ok(sp500Summary);
        } catch (Exception e) {
            System.err.println("[CRITICAL ERROR] Failed to fetch S&P 500 summary:");
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/russell2000")
    public ResponseEntity<?> getRussell2000Summary() {
        try {
            GoldSummaryResponse russellSummary = stateService.getLatestRussell2000Summary();
            if (russellSummary == null) {
                return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                        .body("Russell 2000 engine has not completed first cycle yet.");
            }
            return ResponseEntity.ok(russellSummary);
        } catch (Exception e) {
            System.err.println("[CRITICAL ERROR] Failed to fetch Russell 2000 summary:");
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/history")
    public ResponseEntity<?> getHistoricalScores() {
        try {
            return ResponseEntity.ok(historyRepo.findAll());
        } catch (Exception e) {
            System.err.println("[CRITICAL ERROR] Failed to fetch history:");
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/shifts")
    public ResponseEntity<?> getRecentShifts() {
        try {
            LocalDateTime startOfWeek = LocalDate.now(ZoneId.of("Africa/Johannesburg"))
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    .atStartOfDay();

            return ResponseEntity.ok(
                    shiftRepo.findByChangedAtGreaterThanEqualOrderByChangedAtDesc(startOfWeek)
            );
        } catch (Exception e) {
            System.err.println("[CRITICAL ERROR] Failed to fetch recent shifts:");
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Error: " + e.getMessage());
        }
    }

    @GetMapping("/pair/{symbol}")
    public ResponseEntity<PairScorecardResponse> getPairScorecard(@PathVariable String symbol) {
        PairScorecardResponse response = pairScoringService.getPairScorecard(symbol);
        if (response == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(response);
    }
}