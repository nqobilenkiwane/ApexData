package com.uniforex.apexdata.service;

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

    private static final List<MetricCategory> COMPARISON_CATEGORIES = List.of(
            MetricCategory.ECONOMIC_GROWTH,
            MetricCategory.JOB_MARKET,
            MetricCategory.INFLATION,
            MetricCategory.CAPITAL_FLOWS
    );

    private final DashboardStateService stateService;

    public PairScoringService(DashboardStateService stateService) {
        this.stateService = stateService;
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

        // 1. Raw Base vs. Quote Spreads
        for (MetricCategory cat : COMPARISON_CATEGORIES) {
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

            if (cat == MetricCategory.CAPITAL_FLOWS) {
                flowsAndCotScore += rawSpread;
            } else {
                macroDifferentialScore += rawSpread;
            }
        }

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

        // 3. Technicals — Raw pair chart (EUR already pulls EURUSD=X)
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
        String overallBias = getUniversalBiasLabel(totalScore);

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
}