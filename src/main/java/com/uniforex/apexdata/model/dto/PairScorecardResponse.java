package com.uniforex.apexdata.model.dto;

import com.uniforex.apexdata.model.MarketMetric;
import com.uniforex.apexdata.model.MetricCategory;

import java.util.List;

public record PairScorecardResponse(
        String pair,
        String baseCurrency,
        String quoteCurrency,
        int totalScore,
        int maxScore,
        String overallBias,
        List<PillarScore> pillars,
        List<CategoryComparison> categories
) {
    public record PillarScore(
            String name,
            int score
    ) {}

    public record CategoryComparison(
            MetricCategory category,
            String mode, // "COMPARISON" (Base - Quote) or "RAW_PAIR" (COT / Technicals)
            int baseScore,
            int quoteScore,
            int rawSpread,
            int normalizedScore,
            List<MarketMetric> baseMetrics,
            List<MarketMetric> quoteMetrics
    ) {}
}