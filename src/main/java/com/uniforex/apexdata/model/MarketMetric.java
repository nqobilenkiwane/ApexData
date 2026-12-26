package com.uniforex.apexdata.model;

import java.time.LocalDateTime;

public record MarketMetric(
        String currency,
        String name,
        double actualValue,
        double forecastValue,
        int scoreDelta,
        MetricCategory category,
        LocalDateTime lastUpdated
) {
    // Backward-compatible 6-arg constructor (defaults to USD)
    public MarketMetric(String name, double actualValue, double forecastValue, int scoreDelta, MetricCategory category, LocalDateTime lastUpdated) {
        this("USD", name, actualValue, forecastValue, scoreDelta, category, lastUpdated);
    }

    // Backward-compatible 5-arg constructor (defaults to USD)
    public MarketMetric(String name, double actualValue, double forecastValue, int scoreDelta, MetricCategory category) {
        this("USD", name, actualValue, forecastValue, scoreDelta, category, null);
    }

    // New 6-arg constructor with explicit currency
    public MarketMetric(String currency, String name, double actualValue, double forecastValue, int scoreDelta, MetricCategory category) {
        this(currency, name, actualValue, forecastValue, scoreDelta, category, null);
    }
}