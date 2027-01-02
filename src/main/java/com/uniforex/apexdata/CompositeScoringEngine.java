package com.uniforex.apexdata;

import com.uniforex.apexdata.model.MarketMetric;
import com.uniforex.apexdata.model.MetricCategory;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CompositeScoringEngine {

    /**
     * Iterates through raw metrics, applies mathematical scoring logic,
     * and returns a list of scored metrics.
     */
    public List<MarketMetric> applyScores(List<MarketMetric> rawMetrics) {
        List<MarketMetric> scoredMetrics = new ArrayList<>();

        for (MarketMetric m : rawMetrics) {
            int score;

            boolean isCalendarMetric = m.category() == MetricCategory.ECONOMIC_GROWTH
                    || m.category() == MetricCategory.JOB_MARKET
                    || m.category() == MetricCategory.INFLATION;

            if (isCalendarMetric || m.forecastValue() != 0.0) {
                // PRIORITY: Score surprise factor even if an estimate/forecast is 0.0
                score = scoreSurprise(m);
            } else {
                // FALLBACK: Absolute threshold scoring for metrics without estimates
                switch (m.name()) {
                    case "Unemployment Rate":
                        score = scoreLaborMarket(m.actualValue());
                        break;
                    case "NFP (Jobs)":
                        score = scoreNfp(m.actualValue());
                        break;
                    case "Real GDP":
                        score = scoreGdp(m.actualValue());
                        break;
                    case "Retail Sales (MoM)":
                        score = scoreRetailSales(m.actualValue());
                        break;
                    case "YoY Inflation":
                        score = m.actualValue() > 2.0 ? 1 : -1;
                        break;
                    case "10Y Treasury Yield":
                        score = scoreAbsoluteYield(m.actualValue(), 4.00);
                        break;
                    case "2Y Treasury Yield":
                        score = scoreAbsoluteYield(m.actualValue(), 4.50);
                        break;
                    case "10s2s Yield Curve Spread":
                        score = scoreYieldCurve(m.actualValue());
                        break;
                    case "COT Net Positioning":
                        score = m.actualValue() > 0 ? 1 : (m.actualValue() < 0 ? -1 : 0);
                        break;
                    case "COT Long Percentage":
                        double pct = m.actualValue();
                        if (pct >= 80) score = -1;
                        else if (pct <= 20) score = 1;
                        else if (pct >= 55) score = 1;
                        else if (pct <= 45) score = -1;
                        else score = 0;
                        break;
                    case "10Y Bund Yield":
                        score = scoreAbsoluteYield(m.actualValue(), 2.75);
                        break;
                    case "2Y Bund Yield":
                        score = scoreAbsoluteYield(m.actualValue(), 2.50);
                        break;
                    case "10s2s Bund Spread":
                        score = scoreYieldCurve(m.actualValue());
                        break;
                    case "10Y Gilt Yield":
                        score = scoreAbsoluteYield(m.actualValue(), 4.25);
                        break;
                    case "2Y Gilt Yield":
                        score = scoreAbsoluteYield(m.actualValue(), 4.00);
                        break;
                    case "10s2s Gilt Spread":
                        score = scoreYieldCurve(m.actualValue());
                        break;
                    default:
                        // Preserve pre-scored metrics (e.g., COT WoW Delta, Technical Momentum)
                        score = m.scoreDelta();
                }
            }
            scoredMetrics.add(new MarketMetric(
                    m.currency(),
                    m.name(),
                    m.actualValue(),
                    m.forecastValue(),
                    score,
                    m.category(),
                    m.lastUpdated()
            ));
        }
        return scoredMetrics;
    }

    /**
     * Calculates the Surprise Factor (Actual - Forecast) and assigns a directional score.
     */
    public int scoreSurprise(MarketMetric metric) {
        double surprise = metric.actualValue() - metric.forecastValue();
        double epsilon = 0.0001;

        if (Math.abs(surprise) < epsilon) {
            return 0; // Neutral (Met expectations)
        }

        // Inverse indicators: Higher than forecast is bearish for currency/growth
        String lowerName = metric.name().toLowerCase();
        boolean isInverse = lowerName.contains("unemployment rate")
                || lowerName.contains("jobless claims")
                || lowerName.contains("unemployment change")
                || lowerName.contains("claimant count");

        if (isInverse) {
            return surprise > 0 ? -1 : 1;
        } else {
            return surprise > 0 ? 1 : -1;
        }
    }

    /**
     * Groups metrics by Category and calculates category-level sub-scores.
     */
    public Map<MetricCategory, Integer> calculateCategoryScores(List<MarketMetric> scoredMetrics) {
        return scoredMetrics.stream()
                .collect(Collectors.groupingBy(
                        MarketMetric::category,
                        Collectors.summingInt(MarketMetric::scoreDelta)
                ));
    }

    /**
     * Calculates the overall total score across all metrics in the list.
     */
    public int calculateTotalScore(List<MarketMetric> scoredMetrics) {
        return scoredMetrics.stream().mapToInt(MarketMetric::scoreDelta).sum();
    }

    // ========================================================================
    // DECOUPLED MACRO & CROSS-ASSET LOGIC
    // ========================================================================

    /**
     * Isolates macroeconomic fundamentals (Growth, Jobs, Inflation, Yields)
     * by excluding asset-specific Technical and COT categories.
     */
    public int calculateMacroSubtotal(List<MarketMetric> scoredMetrics) {
        return scoredMetrics.stream()
                .filter(m -> isMacroCategory(m.category()))
                .mapToInt(MarketMetric::scoreDelta)
                .sum();
    }

    /**
     * Filters out asset-specific technical and sentiment/institutional categories.
     */
    public boolean isMacroCategory(MetricCategory category) {
        if (category == null) return false;
        String name = category.name().toUpperCase();
        return !name.contains("TECHNICAL")
                && !name.contains("COT")
                && !name.contains("SENTIMENT")
                && !name.contains("INSTITUTIONAL");
    }

    /**
     * Calculates a dedicated XAUUSD composite score using the inverted USD
     * macroeconomic baseline combined with Gold-specific COT and technical overlays.
     *
     * Formula: (USD_Macro_Subtotal * -1) + Gold_COT_Score + Gold_Technical_Score
     */
    public int calculateGoldCompositeScore(int usdMacroSubtotal, int goldCotScore, int goldTechScore) {
        int invertedMacro = usdMacroSubtotal * -1;
        return invertedMacro + goldCotScore + goldTechScore;
    }

    /**
     * Evaluates Gold CFTC Commitment of Traders (Non-Commercial Speculator positioning).
     */
    public int scoreGoldCot(long nonCommercialLongs, long nonCommercialShorts, long previousNetPosition) {
        long currentNet = nonCommercialLongs - nonCommercialShorts;

        // Hedge funds aggressively expanding net longs
        if (currentNet > previousNetPosition && currentNet > 0) {
            return 1;
        }
        // Hedge funds aggressively expanding net shorts
        else if (currentNet < previousNetPosition && currentNet < 0) {
            return -1;
        }
        return 0;
    }

    /**
     * Evaluates standalone technical momentum for an asset.
     */
    public int scoreTechnicals(double currentPrice, double sma200, double rsi14) {
        boolean isUptrend = currentPrice > sma200;
        boolean isBullishMomentum = rsi14 > 50.0 && rsi14 < 70.0;
        boolean isBearishMomentum = rsi14 < 50.0 && rsi14 > 30.0;

        if (isUptrend && isBullishMomentum) {
            return 1;
        } else if (!isUptrend && isBearishMomentum) {
            return -1;
        }
        return 0;
    }

    // ========================================================================
    // BIAS LABELS & ABSOLUTE THRESHOLDS
    // ========================================================================

    public String getOverallBiasLabel(int totalScore) {
        if (totalScore >= 10) return "STRONGLY BULLISH";
        if (totalScore >= 4) return "BULLISH";
        if (totalScore >= -3) return "NEUTRAL";
        if (totalScore >= -9) return "BEARISH";
        return "STRONGLY BEARISH";
    }

    // Kept for backward compatibility with existing callers; delegates to universal thresholds.
    public String getOverallBiasLabel(int totalScore, int maxPossibleScore) {
        return getOverallBiasLabel(totalScore);
    }

    public int scoreLaborMarket(double unemploymentRate) {
        if (unemploymentRate < 4.0) {
            return 1;
        } else if (unemploymentRate > 4.5) {
            return -1;
        }
        return 0;
    }

    public int scoreNfp(double nfpChange) {
        if (nfpChange > 150.0) {
            return 1;
        } else if (nfpChange < 100.0) {
            return -1;
        }
        return 0;
    }

    public int scoreGdp(double gdp) {
        if (gdp > 2.5) {
            return 1;
        } else if (gdp < 1.0) {
            return -1;
        }
        return 0;
    }

    public int scoreRetailSales(double momRetailSales) {
        if (momRetailSales > 0.1) {
            return 1;
        } else if (momRetailSales < -0.1) {
            return -1;
        }
        return 0;
    }

    public int scoreAbsoluteYield(double currentYield, double baselineThreshold) {
        if (currentYield >= baselineThreshold) {
            return 1;
        } else if (currentYield <= baselineThreshold - 0.75) {
            return -1;
        }
        return 0;
    }

    public int scoreYieldCurve(double yieldCurve) {
        if (yieldCurve <= -0.10) {
            return 1;  // Inverted curve (Recession risk / USD safe-haven demand)
        } else if (yieldCurve >= 0.20) {
            return -1; // Normal curve steepening
        }
        return 0;
    }

    public record PairYieldDiffResult(
            Double spread2YBps,
            int score2Y,
            Double spread10YBps,
            int score10Y,
            int totalCapitalFlowsScore
    ) {}

    /**
     * Scores a raw yield differential (baseYield - quoteYield) in percentage points.
     * Uses a 25 bps (0.25%) neutral band so minor daily noise stays 0.
     */
    public int scoreYieldDifferential(double baseYield, double quoteYield) {
        double spread = baseYield - quoteYield;
        double threshold = 0.25; // 25 bps

        if (spread >= threshold) {
            return 1;
        } else if (spread <= -threshold) {
            return -1;
        }
        return 0;
    }

    /**
     * Calculates Forex pair CAPITAL_FLOWS from raw 2Y and 10Y yields (Base - Quote)
     * instead of subtracting separate domestic threshold scores.
     */
    public PairYieldDiffResult calculatePairCapitalFlows(
            List<MarketMetric> baseMetrics,
            List<MarketMetric> quoteMetrics) {

        Double base2Y = findYieldByTenor(baseMetrics, "2Y");
        Double quote2Y = findYieldByTenor(quoteMetrics, "2Y");
        Double base10Y = findYieldByTenor(baseMetrics, "10Y");
        Double quote10Y = findYieldByTenor(quoteMetrics, "10Y");

        Double spread2YBps = null;
        int score2Y = 0;
        if (base2Y != null && quote2Y != null) {
            spread2YBps = Math.round((base2Y - quote2Y) * 1000.0) / 10.0;
            score2Y = scoreYieldDifferential(base2Y, quote2Y);
        }

        Double spread10YBps = null;
        int score10Y = 0;
        if (base10Y != null && quote10Y != null) {
            spread10YBps = Math.round((base10Y - quote10Y) * 1000.0) / 10.0;
            score10Y = scoreYieldDifferential(base10Y, quote10Y);
        }

        return new PairYieldDiffResult(
                spread2YBps, score2Y,
                spread10YBps, score10Y,
                score2Y + score10Y
        );
    }

    private Double findYieldByTenor(List<MarketMetric> metrics, String tenor) {
        if (metrics == null) return null;
        String target = tenor.toUpperCase();

        return metrics.stream()
                .filter(m -> m != null && m.category() == MetricCategory.CAPITAL_FLOWS && m.name() != null)
                .filter(m -> {
                    String upper = m.name().toUpperCase();
                    return upper.contains(target) && !upper.contains("10S2S");
                })
                .findFirst()
                .map(MarketMetric::actualValue)
                .orElse(null);
    }
}