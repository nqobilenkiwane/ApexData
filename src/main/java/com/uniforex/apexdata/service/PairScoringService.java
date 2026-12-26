package com.uniforex.apexdata.service;

import com.uniforex.apexdata.CompositeScoringEngine;
import com.uniforex.apexdata.model.MarketMetric;
import com.uniforex.apexdata.model.MetricCategory;
import com.uniforex.apexdata.model.dto.DashboardSummaryResponse;
import com.uniforex.apexdata.model.dto.PairScorecardResponse;
import com.uniforex.apexdata.model.dto.PairScorecardResponse.CategoryComparison;
import com.uniforex.apexdata.model.dto.PairScorecardResponse.PillarScore;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Service
public class PairScoringService {

    private static final int PAIR_MAX_SCORE = 12;

    private static final List<MetricCategory> COMPARISON_CATEGORIES = List.of(
            MetricCategory.ECONOMIC_GROWTH,
            MetricCategory.JOB_MARKET,
            MetricCategory.INFLATION,
            MetricCategory.CAPITAL_FLOWS
    );

    private final DashboardStateService stateService;
    private final CompositeScoringEngine engine;

    public PairScoringService(DashboardStateService stateService, CompositeScoringEngine engine) {
        this.stateService = stateService;
        this.engine = engine;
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
        int technicalScore = 0;

        // 1. Normalized Base vs. Quote Comparisons (-2 to +2 each)
        for (MetricCategory cat : COMPARISON_CATEGORIES) {
            int baseCatScore = getCategoryScore(baseSummary, cat);
            int quoteCatScore = getCategoryScore(quoteSummary, cat);
            int rawSpread = baseCatScore - quoteCatScore;
            int normalized = normalizeSpread(rawSpread);

            categories.add(new CategoryComparison(
                    cat,
                    "COMPARISON",
                    baseCatScore,
                    quoteCatScore,
                    rawSpread,
                    normalized,
                    filterMetrics(baseSummary, cat),
                    filterMetrics(quoteSummary, cat)
            ));

            if (cat == MetricCategory.CAPITAL_FLOWS) {
                flowsAndCotScore += normalized;
            } else {
                macroDifferentialScore += normalized;
            }
        }

        // 2. Institutional Activity (COT) — Raw pair contract for direct USD majors (-3 to +3)
        int cotScore;
        List<MarketMetric> cotBaseMetrics;
        List<MarketMetric> cotQuoteMetrics = Collections.emptyList();
        String cotMode;

        if ("USD".equals(quote)) {
            // Direct USD major (e.g., EURUSD, GBPUSD): CFTC futures contract IS the pair
            cotScore = getCategoryScore(baseSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotBaseMetrics = filterMetrics(baseSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotMode = "RAW_PAIR";
        } else if ("USD".equals(base)) {
            // Inverted USD major (e.g., USDJPY, USDCAD): Invert quote CFTC contract
            cotScore = -getCategoryScore(quoteSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotBaseMetrics = filterMetrics(quoteSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotMode = "RAW_PAIR";
        } else {
            // Non-USD cross (e.g., EURGBP): Compare Base - Quote normalized
            int bCot = getCategoryScore(baseSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            int qCot = getCategoryScore(quoteSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotScore = normalizeSpread(bCot - qCot);
            cotBaseMetrics = filterMetrics(baseSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotQuoteMetrics = filterMetrics(quoteSummary, MetricCategory.INSTITUTIONAL_ACTIVITY);
            cotMode = "COMPARISON";
        }

        flowsAndCotScore += cotScore;
        categories.add(new CategoryComparison(
                MetricCategory.INSTITUTIONAL_ACTIVITY,
                cotMode,
                cotScore,
                0,
                cotScore,
                cotScore,
                cotBaseMetrics,
                cotQuoteMetrics
        ));

        // 3. Technicals — Raw pair chart (EUR already pulls EURUSD=X) (-1 to +1)
        int techScore = getCategoryScore(baseSummary, MetricCategory.TECHNICALS);
        List<MarketMetric> techMetrics = filterMetrics(baseSummary, MetricCategory.TECHNICALS);
        technicalScore = techScore;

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

        int totalScore = macroDifferentialScore + flowsAndCotScore + technicalScore;
        String overallBias = engine.getOverallBiasLabel(totalScore, PAIR_MAX_SCORE);

        List<PillarScore> pillars = List.of(
                new PillarScore("Macro Differential", macroDifferentialScore),
                new PillarScore("Flows & COT", flowsAndCotScore),
                new PillarScore("Pair Technicals", technicalScore)
        );

        return new PairScorecardResponse(
                pair,
                base,
                quote,
                totalScore,
                PAIR_MAX_SCORE,
                overallBias,
                pillars,
                categories
        );
    }

    private DashboardSummaryResponse resolveCurrencySummary(String currency) {
        return switch (currency) {
            case "USD" -> stateService.getLatestSummary();
            case "EUR" -> stateService.getLatestEurSummary();
            default -> null;
        };
    }

    private int normalizeSpread(int spread) {
        if (spread >= 3) return 2;
        if (spread >= 1) return 1;
        if (spread <= -3) return -2;
        if (spread <= -1) return -1;
        return 0;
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
}