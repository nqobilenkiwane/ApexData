package com.uniforex.apexdata.service;

import com.uniforex.apexdata.CompositeScoringEngine;
import com.uniforex.apexdata.CompositeScoringEngine.PairYieldDiffResult;
import com.uniforex.apexdata.model.MarketMetric;
import com.uniforex.apexdata.model.MetricCategory;
import com.uniforex.apexdata.model.dto.DashboardSummaryResponse;
import com.uniforex.apexdata.model.dto.PairScorecardResponse;
import com.uniforex.apexdata.model.dto.PairScorecardResponse.CategoryComparison;
import com.uniforex.apexdata.model.dto.PairScorecardResponse.PillarScore;
import com.uniforex.apexdata.model.entity.HistoricalScoreEntity;
import com.uniforex.apexdata.repository.HistoricalScoreRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
public class PairScoringService {

    private static final List<MetricCategory> MACRO_COMPARISON_CATEGORIES = List.of(
            MetricCategory.ECONOMIC_GROWTH,
            MetricCategory.JOB_MARKET,
            MetricCategory.INFLATION
    );

    private final DashboardStateService stateService;
    private final CompositeScoringEngine scoringEngine;
    private final HistoricalScoreRepository historicalScoreRepository;

    private static final List<String> TRACKED_PAIRS = List.of(
            "EURUSD",
            "GBPUSD",
            "EURGBP"
    );

    public PairScoringService(DashboardStateService stateService, CompositeScoringEngine scoringEngine, HistoricalScoreRepository historicalScoreRepository) {
        this.historicalScoreRepository = historicalScoreRepository;
        this.stateService = stateService;
        this.scoringEngine = scoringEngine;
    }

    public PairScorecardResponse getPairScorecard(String rawPair) {
        if (rawPair == null || rawPair.trim().length() != 6) {
            return null;
        }

        String pair = rawPair.trim().toUpperCase();
        String base = pair.substring(0, 3);
        String quote = pair.substring(3, 6);

        DashboardSummaryResponse baseSummary = resolveCurrencySummary(base);
        DashboardSummaryResponse quoteSummary = resolveCurrencySummary(quote);

        if (baseSummary == null || quoteSummary == null) {
            return null;
        }

        List<CategoryComparison> categories = new ArrayList<>();
        int macroDifferentialScore = 0;
        int flowsAndCotScore = 0;

        // 1. Macro Differential (Base - Quote beat-vs-miss spreads)
        for (MetricCategory cat : MACRO_COMPARISON_CATEGORIES) {
            int baseCatScore = getCategoryScore(baseSummary, cat);
            int quoteCatScore = getCategoryScore(quoteSummary, cat);
            int rawSpread = baseCatScore - quoteCatScore;

            categories.add(new CategoryComparison(
                    cat,
                    "COMPARISON",
                    baseCatScore,
                    quoteCatScore,
                    rawSpread,
                    rawSpread,
                    filterMetrics(baseSummary, cat),
                    filterMetrics(quoteSummary, cat)
            ));

            macroDifferentialScore += rawSpread;
        }

        // 1b. Capital Flows — Raw 2Y & 10Y yield differentials (Base - Quote)
        List<MarketMetric> baseCapMetrics = filterMetrics(baseSummary, MetricCategory.CAPITAL_FLOWS);
        List<MarketMetric> quoteCapMetrics = filterMetrics(quoteSummary, MetricCategory.CAPITAL_FLOWS);
        PairYieldDiffResult yieldDiff = scoringEngine.calculatePairCapitalFlows(baseCapMetrics, quoteCapMetrics);

        List<MarketMetric> spreadMetrics = new ArrayList<>();
        if (yieldDiff.spread2YBps() != null) {
            spreadMetrics.add(new MarketMetric(
                    pair,
                    "2Y Yield Spread (" + base + "-" + quote + " bps)",
                    yieldDiff.spread2YBps(),
                    0.0,
                    yieldDiff.score2Y(),
                    MetricCategory.CAPITAL_FLOWS
            ));
        }
        if (yieldDiff.spread10YBps() != null) {
            spreadMetrics.add(new MarketMetric(
                    pair,
                    "10Y Yield Spread (" + base + "-" + quote + " bps)",
                    yieldDiff.spread10YBps(),
                    0.0,
                    yieldDiff.score10Y(),
                    MetricCategory.CAPITAL_FLOWS
            ));
        }

        int capitalFlowsScore = yieldDiff.totalCapitalFlowsScore();
        flowsAndCotScore += capitalFlowsScore;

        categories.add(new CategoryComparison(
                MetricCategory.CAPITAL_FLOWS,
                "RAW_PAIR",
                capitalFlowsScore,
                0,
                capitalFlowsScore,
                capitalFlowsScore,
                spreadMetrics,
                Collections.emptyList()
        ));

        // 2. Institutional Activity (COT) — Raw pair contract for USD majors, raw spread for crosses
        int cotScore;
        int cotBaseScore = 0;
        int cotQuoteScore = 0;
        List<MarketMetric> cotBaseMetrics;
        List<MarketMetric> cotQuoteMetrics = Collections.emptyList();
        String cotMode;

        if ("USD".equals(quote)) {
            cotScore = getCategoryScore(baseSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotBaseScore = cotScore;
            cotBaseMetrics = filterMetrics(baseSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotMode = "RAW_PAIR";
        } else if ("USD".equals(base)) {
            cotScore = -getCategoryScore(quoteSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotBaseScore = cotScore;
            cotBaseMetrics = filterMetrics(quoteSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotMode = "RAW_PAIR";
        } else {
            cotBaseScore = getCategoryScore(baseSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotQuoteScore = getCategoryScore(quoteSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotScore = cotBaseScore - cotQuoteScore;
            cotBaseMetrics = filterMetrics(baseSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotQuoteMetrics = filterMetrics(quoteSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotMode = "COMPARISON";
        }

        flowsAndCotScore += cotScore;
        categories.add(new CategoryComparison(
                MetricCategory.INSTITUTIONAL_ACTIVITY,
                cotMode,
                cotBaseScore,
                cotQuoteScore,
                cotScore,
                cotScore,
                cotBaseMetrics,
                cotQuoteMetrics
        ));

        // 3. Technicals — Dedicated pair cache if present (e.g., EURGBP), otherwise base currency chart (EURUSD, GBPUSD)
        MarketMetric dedicatedPairTech = stateService.getPairTechnicalMetric(pair);
        int techScore;
        List<MarketMetric> techMetrics;

        if (dedicatedPairTech != null) {
            techScore = dedicatedPairTech.scoreDelta();
            techMetrics = List.of(dedicatedPairTech);
        } else {
            techScore = getCategoryScore(baseSummary, MetricCategory.TECHNICALS);
            techMetrics = filterMetrics(baseSummary, MetricCategory.TECHNICALS);
        }

        categories.add(new CategoryComparison(
                MetricCategory.TECHNICALS,
                "RAW_PAIR",
                techScore,
                0,
                techScore,
                techScore,
                techMetrics,
                Collections.emptyList()
        ));

        int totalScore = macroDifferentialScore + flowsAndCotScore + techScore;
        String overallBias = getUniversalBiasLabel(totalScore);

        List<PillarScore> pillars = List.of(
                new PillarScore("Macro Differential", macroDifferentialScore),
                new PillarScore("Flows & COT", flowsAndCotScore),
                new PillarScore("Pair Technicals", techScore)
        );

        return new PairScorecardResponse(
                pair,
                base,
                quote,
                totalScore,
                0,
                overallBias,
                pillars,
                categories
        );
    }

    private String getUniversalBiasLabel(int score) {
        if (score >= 10) return "STRONGLY BULLISH";
        if (score >= 4) return "BULLISH";
        if (score >= -3) return "NEUTRAL";
        if (score >= -9) return "BEARISH";
        return "STRONGLY BEARISH";
    }

    private DashboardSummaryResponse resolveCurrencySummary(String currency) {
        return switch (currency) {
            case "USD" -> stateService.getLatestSummary();
            case "EUR" -> stateService.getLatestEurSummary();
            case "GBP" -> stateService.getLatestGbpSummary();
            default -> null;
        };
    }

    private int getCategoryScore(DashboardSummaryResponse summary, MetricCategory category) {
        Map<MetricCategory, Integer> map = summary.categoryScores();
        return (map != null && map.containsKey(category)) ? map.get(category) : 0;
    }

    private List<MarketMetric> filterMetrics(DashboardSummaryResponse summary, MetricCategory category) {
        if (summary.metrics() == null) return Collections.emptyList();
        return summary.metrics().stream()
                .filter(m -> m.category() == category)
                .toList();
    }

    @Scheduled(cron = "0 1 22 * * *", zone = "Africa/Johannesburg")
    public void captureDailyPairSnapshots() {
        System.out.println("Executing Forex Pair EOD Snapshots at 10:01 PM SAST....");
        for (String pair : TRACKED_PAIRS) {
            PairScorecardResponse scorecard = getPairScorecard(pair);
            if (scorecard != null) {
                historicalScoreRepository.save(new HistoricalScoreEntity(
                        pair,
                        scorecard.totalScore(),
                        scorecard.overallBias()
                ));
                System.out.println(pair + " EOD Snapshot saved: "
                        + scorecard.totalScore() + " (" + scorecard.overallBias() + ")");
            }
        }
    }
}