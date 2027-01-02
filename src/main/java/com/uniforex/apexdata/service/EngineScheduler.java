package com.uniforex.apexdata.service;

import com.uniforex.apexdata.CompositeScoringEngine;
import com.uniforex.apexdata.model.MarketMetric;
import com.uniforex.apexdata.model.MetricCategory;
import com.uniforex.apexdata.model.dto.DashboardSummaryResponse;
import com.uniforex.apexdata.model.entity.CalendarEventEntity;
import com.uniforex.apexdata.model.entity.HistoricalScoreEntity;
import com.uniforex.apexdata.repository.CalendarEventRepository;
import com.uniforex.apexdata.repository.HistoricalScoreRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class EngineScheduler {

    private final CalendarEventRepository calendarRepo;
    private final HistoricalScoreRepository historyRepo;
    private final DashboardStateService stateService;

    private final CftcService cftcService;
    private final TechnicalService technicalService;
    private final TreasuryYieldService yieldService;
    private final EconomicCalendarService calendarService;
    private final CompositeScoringEngine engine;

    // Thread-safe caches for USD macro pillars
    private List<MarketMetric> cachedInstitutionalMetrics = Collections.synchronizedList(new ArrayList<>());
    private List<MarketMetric> cachedYieldMetrics = Collections.synchronizedList(new ArrayList<>());
    private volatile TechnicalService.AssetTechnicalData cachedTechData = new TechnicalService.AssetTechnicalData(100.00, 0.920, 50.0);

    // Thread-safe caches for EUR macro pillars
    private List<MarketMetric> cachedEurInstitutionalMetrics = Collections.synchronizedList(new ArrayList<>());
    private List<MarketMetric> cachedEurYieldMetrics = Collections.synchronizedList(new ArrayList<>());
    private volatile TechnicalService.AssetTechnicalData cachedEurTechData = new TechnicalService.AssetTechnicalData(1.080, 1.080, 50.0);

    // Thread-safe caches for GBP macro pillars
    private List<MarketMetric> cachedGbpInstitutionalMetrics = Collections.synchronizedList(new ArrayList<>());
    private List<MarketMetric> cachedGbpYieldMetrics = Collections.synchronizedList(new ArrayList<>());
    private volatile TechnicalService.AssetTechnicalData cachedGbpTechData = new TechnicalService.AssetTechnicalData(1.270, 1.270, 50.0);

    // Cross-pair technicals cache (EUR/GBP)
    private volatile TechnicalService.AssetTechnicalData cachedEurGbpTechData = new TechnicalService.AssetTechnicalData(0.835, 0.835, 50.0);

    public EngineScheduler(
            CalendarEventRepository calendarRepo,
            HistoricalScoreRepository historyRepo,
            DashboardStateService stateService,
            CftcService cftcService,
            TechnicalService technicalService,
            TreasuryYieldService yieldService,
            EconomicCalendarService calendarService,
            CompositeScoringEngine engine) {

        this.calendarRepo = calendarRepo;
        this.historyRepo = historyRepo;
        this.stateService = stateService;
        this.cftcService = cftcService;
        this.technicalService = technicalService;
        this.yieldService = yieldService;
        this.calendarService = calendarService;
        this.engine = engine;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void primeStateOnStartup() {
        System.out.println("\n[SYSTEM] Application Started. Priming dashboard state from database...");
        try {
            refreshMacroData();
            rebuildAndScoreState(false);
        } catch (Exception e) {
            System.err.println("[SYSTEM] Failed to prime state on startup: " + e.getMessage());
        }
    }

    // Runs once every day (MON-FRI) at 9:30 PM SAST, catching all US morning data + FOMC
    @Scheduled(cron = "0 30 21 ? * MON-FRI", zone = "Africa/Johannesburg")
    public void executeCalendarCycle() {
        System.out.println("\n[SYSTEM] Executing Daily Calendar Poll....");
        try {
            List<MarketMetric> liveCalendarEvents = calendarService.fetchLiveCalendarEvents();
            System.out.println("[DEBUG] Calendar Events Found: " + liveCalendarEvents.size());

            if (!liveCalendarEvents.isEmpty()) {
                Map<String, CalendarEventEntity> existingMap = calendarRepo.findAll().stream()
                        .collect(Collectors.toMap(
                                CalendarEventEntity::getId,
                                e -> e,
                                (existing, replacement) -> replacement
                        ));

                List<CalendarEventEntity> eventsToSave = new ArrayList<>();

                for (MarketMetric incoming : liveCalendarEvents) {
                    String key = incoming.currency().toUpperCase() + ":" + incoming.name();
                    CalendarEventEntity existing = existingMap.get(key);

                    if (existing == null) {
                        eventsToSave.add(new CalendarEventEntity(
                                incoming.currency(), incoming.name(), incoming.actualValue(), incoming.forecastValue(), incoming.category()
                        ));
                    } else {
                        boolean actualChanged = !Objects.equals(existing.getActualValue(), incoming.actualValue());
                        boolean estimateChanged = !Objects.equals(existing.getEstimateValue(), incoming.forecastValue());

                        // Only overwrite in DB if a value actually changed; Postgres trigger logs shifts automatically.
                        if (actualChanged || estimateChanged) {
                            eventsToSave.add(new CalendarEventEntity(
                                    incoming.currency(), incoming.name(), incoming.actualValue(), incoming.forecastValue(), incoming.category()
                            ));
                        }
                    }
                }

                if (!eventsToSave.isEmpty()) {
                    calendarRepo.saveAll(eventsToSave);
                    System.out.println("[SYSTEM] Updated " + eventsToSave.size() + " calendar metrics (shifts logged via DB trigger).");
                }
            }

            rebuildAndScoreState(false);

        } catch (Exception e) {
            System.err.println("[API Error] Calendar: " + e.getMessage());
        }
    }

    // 2. SLOW CYCLE: Runs twice a day for Yields, CFTC, and Daily Candle closes.
    @Scheduled(cron = "0 0 0,12 * * *")
    public void executeMacroCycle() {
        System.out.println("\n[SYSTEM] Executing Macro, Yields & Technical Cycle...");
        try {
            cftcService.syncHistoricalCotReports(2);
        } catch (Exception e) {
            System.err.println("[API Error] CFTC Historical Sync: " + e.getMessage());
        }
        refreshMacroData();
        rebuildAndScoreState(true);
    }

    private void refreshMacroData() {
        // USD Pillars
        try {
            cachedInstitutionalMetrics = cftcService.fetchInstitutionalData();
        } catch (Exception e) {
            System.err.println("[API Error] USD CFTC: " + e.getMessage());
        }

        try {
            cachedYieldMetrics = yieldService.fetchLatestYields();
        } catch (Exception e) {
            System.err.println("[API Error] USD Treasury Yields: " + e.getMessage());
        }

        try {
            cachedTechData = technicalService.fetchUsdTechnicals();
        } catch (Exception e) {
            System.err.println("[API Error] USD Technicals: " + e.getMessage());
        }

        // EUR Pillars
        try {
            cachedEurInstitutionalMetrics = cftcService.fetchEurInstitutionalData();
        } catch (Exception e) {
            System.err.println("[API Error] EUR CFTC: " + e.getMessage());
        }

        try {
            cachedEurYieldMetrics = yieldService.fetchEurYields();
        } catch (Exception e) {
            System.err.println("[API Error] EUR Bund Yields: " + e.getMessage());
        }

        try {
            cachedEurTechData = technicalService.fetchEurTechnicals();
        } catch (Exception e) {
            System.err.println("[API Error] EUR Technicals: " + e.getMessage());
        }

        // GBP Pillars
        try {
            cachedGbpInstitutionalMetrics = cftcService.fetchGbpInstitutionalData();
        } catch (Exception e) {
            System.err.println("[API Error] GBP CFTC: " + e.getMessage());
        }

        try {
            cachedGbpYieldMetrics = yieldService.fetchGbpYields();
        } catch (Exception e) {
            System.err.println("[API Error] GBP Gilt Yields: " + e.getMessage());
        }

        try {
            cachedGbpTechData = technicalService.fetchGbpTechnicals();
        } catch (Exception e) {
            System.err.println("[API Error] GBP Technicals: " + e.getMessage());
        }

        // Cross-Pair Technicals
        try {
            cachedEurGbpTechData = technicalService.fetchForexPairTechnicals("EURGBP");
        } catch (Exception e) {
            System.err.println("[API Error] EURGBP Technicals: " + e.getMessage());
        }
    }

    private synchronized void rebuildAndScoreState(boolean recordHistoricalSnapshot) {
        // ====================================================================
        // 1. USD PIPELINE (Max Score: +/- 22)
        // ====================================================================
        System.out.println("Executing US Dollar (DXY) Data Pipeline...");
        Map<String, MarketMetric> persistedUsdState = calendarRepo.findByCurrency("USD").stream()
                .collect(Collectors.toMap(
                        CalendarEventEntity::getMetricName,
                        e -> new MarketMetric(
                                e.getCurrency(),
                                e.getMetricName(),
                                e.getActualValue(),
                                e.getEstimateValue(),
                                0,
                                e.getCategory(),
                                e.getLastUpdated()
                        ),
                        (existing, replacement) -> replacement
                ));

        List<MarketMetric> combinedMetrics = new ArrayList<>(persistedUsdState.values());
        combinedMetrics.addAll(cachedInstitutionalMetrics);
        combinedMetrics.addAll(cachedYieldMetrics);

        List<MarketMetric> scoredMetrics = new ArrayList<>(engine.applyScores(combinedMetrics));

        if (cachedTechData != null && cachedTechData.currentPrice() > 0) {
            int techScore = engine.scoreTechnicals(
                    cachedTechData.currentPrice(),
                    cachedTechData.sma200(),
                    cachedTechData.rsi14()
            );
            scoredMetrics.add(new MarketMetric(
                    "USD",
                    "Technical Momentum",
                    cachedTechData.currentPrice(),
                    0.0,
                    techScore,
                    MetricCategory.TECHNICALS
            ));
        }

        int totalScore = engine.calculateTotalScore(scoredMetrics);
        String overallBias = engine.getOverallBiasLabel(totalScore, 22);
        Map<MetricCategory, Integer> categoryScores = engine.calculateCategoryScores(scoredMetrics);

        if (recordHistoricalSnapshot) {
            historyRepo.save(new HistoricalScoreEntity("USD", totalScore, overallBias));
        }

        DashboardSummaryResponse summary = new DashboardSummaryResponse(
                totalScore, overallBias, categoryScores, scoredMetrics
        );
        stateService.setLatestSummary(summary);
        System.out.println("USD Pipeline completed successfully: " + totalScore + " (" + overallBias + ")");

        // ====================================================================
        // 2. EUR PIPELINE (Max Score: +/- 21)
        // ====================================================================
        System.out.println("Executing Euro (EUR) Data Pipeline...");
        Map<String, MarketMetric> persistedEurState = calendarRepo.findByCurrency("EUR").stream()
                .collect(Collectors.toMap(
                        CalendarEventEntity::getMetricName,
                        e -> new MarketMetric(
                                e.getCurrency(),
                                e.getMetricName(),
                                e.getActualValue(),
                                e.getEstimateValue(),
                                0,
                                e.getCategory(),
                                e.getLastUpdated()
                        ),
                        (existing, replacement) -> replacement
                ));

        List<MarketMetric> combinedEurMetrics = new ArrayList<>(persistedEurState.values());
        combinedEurMetrics.addAll(cachedEurInstitutionalMetrics);
        combinedEurMetrics.addAll(cachedEurYieldMetrics);

        List<MarketMetric> scoredEurMetrics = new ArrayList<>(engine.applyScores(combinedEurMetrics));

        if (cachedEurTechData != null && cachedEurTechData.currentPrice() > 0) {
            int eurTechScore = engine.scoreTechnicals(
                    cachedEurTechData.currentPrice(),
                    cachedEurTechData.sma200(),
                    cachedEurTechData.rsi14()
            );
            scoredEurMetrics.add(new MarketMetric(
                    "EUR",
                    "Technical Momentum",
                    cachedEurTechData.currentPrice(),
                    0.0,
                    eurTechScore,
                    MetricCategory.TECHNICALS
            ));
        }

        int eurTotalScore = engine.calculateTotalScore(scoredEurMetrics);
        String eurOverallBias = engine.getOverallBiasLabel(eurTotalScore, 21);
        Map<MetricCategory, Integer> eurCategoryScores = engine.calculateCategoryScores(scoredEurMetrics);

        if (recordHistoricalSnapshot) {
            historyRepo.save(new HistoricalScoreEntity("EUR", eurTotalScore, eurOverallBias));
        }

        DashboardSummaryResponse eurSummary = new DashboardSummaryResponse(
                eurTotalScore, eurOverallBias, eurCategoryScores, scoredEurMetrics
        );
        stateService.setLatestEurSummary(eurSummary);
        System.out.println("EUR Pipeline completed successfully: " + eurTotalScore + " (" + eurOverallBias + ")");

        // ====================================================================
        // 2b. GBP PIPELINE (Max Score: +/- 20)
        // ====================================================================
        System.out.println("Executing British Pound (GBP) Data Pipeline...");
        Map<String, MarketMetric> persistedGbpState = calendarRepo.findByCurrency("GBP").stream()
                .collect(Collectors.toMap(
                        CalendarEventEntity::getMetricName,
                        e -> new MarketMetric(
                                e.getCurrency(),
                                e.getMetricName(),
                                e.getActualValue(),
                                e.getEstimateValue(),
                                0,
                                e.getCategory(),
                                e.getLastUpdated()
                        ),
                        (existing, replacement) -> replacement
                ));

        List<MarketMetric> combinedGbpMetrics = new ArrayList<>(persistedGbpState.values());
        combinedGbpMetrics.addAll(cachedGbpInstitutionalMetrics);
        combinedGbpMetrics.addAll(cachedGbpYieldMetrics);

        List<MarketMetric> scoredGbpMetrics = new ArrayList<>(engine.applyScores(combinedGbpMetrics));

        if (cachedGbpTechData != null && cachedGbpTechData.currentPrice() > 0) {
            int gbpTechScore = engine.scoreTechnicals(
                    cachedGbpTechData.currentPrice(),
                    cachedGbpTechData.sma200(),
                    cachedGbpTechData.rsi14()
            );
            scoredGbpMetrics.add(new MarketMetric(
                    "GBP",
                    "Technical Momentum",
                    cachedGbpTechData.currentPrice(),
                    0.0,
                    gbpTechScore,
                    MetricCategory.TECHNICALS
            ));
        }

        int gbpTotalScore = engine.calculateTotalScore(scoredGbpMetrics);
        String gbpOverallBias = engine.getOverallBiasLabel(gbpTotalScore, 20);
        Map<MetricCategory, Integer> gbpCategoryScores = engine.calculateCategoryScores(scoredGbpMetrics);

        if (recordHistoricalSnapshot) {
            historyRepo.save(new HistoricalScoreEntity("GBP", gbpTotalScore, gbpOverallBias));
        }

        DashboardSummaryResponse gbpSummary = new DashboardSummaryResponse(
                gbpTotalScore, gbpOverallBias, gbpCategoryScores, scoredGbpMetrics
        );
        stateService.setLatestGbpSummary(gbpSummary);
        System.out.println("GBP Pipeline completed successfully: " + gbpTotalScore + " (" + gbpOverallBias + ")");

        // Cache dedicated cross-pair technicals (EUR/GBP)
        if (cachedEurGbpTechData != null && cachedEurGbpTechData.currentPrice() > 0) {
            int eurGbpTechScore = engine.scoreTechnicals(
                    cachedEurGbpTechData.currentPrice(),
                    cachedEurGbpTechData.sma200(),
                    cachedEurGbpTechData.rsi14()
            );
            stateService.setPairTechnicalMetric("EURGBP", new MarketMetric(
                    "EURGBP",
                    "Technical Momentum",
                    cachedEurGbpTechData.currentPrice(),
                    0.0,
                    eurGbpTechScore,
                    MetricCategory.TECHNICALS
            ));
        }

        // ====================================================================
        // 3. CROSS-ASSET PIPELINES
        // ====================================================================
        stateService.updateGoldPipeline(this.cftcService, this.technicalService, this.engine);
        stateService.updateSilverPipeline(this.cftcService, this.technicalService, this.engine);
        stateService.updateNasdaqPipeline(this.cftcService, this.technicalService, this.engine);
        stateService.updateDowPipeline(this.cftcService, this.technicalService, this.engine);
        stateService.updateSp500Pipeline(this.cftcService, this.technicalService, this.engine);
        stateService.updateRussell2000Pipeline(this.cftcService, this.technicalService, this.engine);

        System.out.printf("[SYSTEM] Dashboard State Rebuilt. USD (%+d / %s) | EUR (%+d / %s) | GBP (%+d / %s).\n",
                totalScore, overallBias, eurTotalScore, eurOverallBias, gbpTotalScore, gbpOverallBias);
    }
}