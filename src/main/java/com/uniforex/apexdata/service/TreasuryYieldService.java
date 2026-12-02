package com.uniforex.apexdata.service;

import com.uniforex.apexdata.model.MarketMetric;
import com.uniforex.apexdata.model.MetricCategory;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class TreasuryYieldService {

    private static final String TREASURY_CURRENT_MONTH_XML =
            "https://home.treasury.gov/resource-center/data-chart-center/interest-rates/current-month/par-yield-curve/view-xml/current-month.xml";

    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";

    private final HttpClient httpClient;
    private volatile List<MarketMetric> lastKnownYields;

    public TreasuryYieldService() {
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    public List<MarketMetric> fetchLatestYields() throws Exception {
        Exception lastError = null;

        // 1. Primary: Official Treasury current-month XML (fastest, same-day US close)
        try {
            List<MarketMetric> metrics = fetchFromTreasuryCurrentMonth();
            this.lastKnownYields = metrics;
            return metrics;
        } catch (Exception treasuryEx) {
            System.err.println("[Treasury Current-Month XML Warning] " + treasuryEx.getMessage());
            lastError = treasuryEx;
        }

        // 2. Fallback: FRED public CSV (covers 1st-of-month rollover & Treasury outages).
        try {
            double twoYearYield = fetchFredLatest("DGS2");
            double tenYearYield = fetchFredLatest("DGS10");
            List<MarketMetric> metrics = buildMetrics(twoYearYield, tenYearYield);
            this.lastKnownYields = metrics;
            return metrics;
        } catch (Exception fredEx) {
            System.err.println("[Treasury FRED Fallback Warning] " + fredEx.getMessage());
            lastError = fredEx;
        }

        // 3. Last resort: Cached values so Capital Flows never drops off the dashboard
        if (lastKnownYields != null) {
            System.err.println("[Treasury Fallback] Returning cached yields after upstream error.");
            return new ArrayList<>(lastKnownYields);
        }

        throw new RuntimeException(
                "All Treasury yield feeds failed: " + (lastError != null ? lastError.getMessage() : "unknown error"),
                lastError
        );
    }

    private List<MarketMetric> fetchFromTreasuryCurrentMonth() throws Exception {
        HttpResponse<String> response = sendRequest(
                TREASURY_CURRENT_MONTH_XML,
                "application/xml, text/xml;q=0.9, */*;q=0.8"
        );
        String body = response.body().replace("\uFEFF", "").trim();

        // Allow <pre><feed ...> wrapper while rejecting HTML error pages
        if (response.statusCode() != 200 || !body.startsWith("<")
                || body.regionMatches(true, 0, "<!DOCTYPE", 0, 9)
                || body.regionMatches(true, 0, "<html", 0, 5)) {
            throw new RuntimeException("HTTP " + response.statusCode() + " non-XML response: " + preview(body));
        }

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));

        Double twoYearYield = extractLastValidDouble(doc.getElementsByTagName("d:BC_2YEAR"));
        Double tenYearYield = extractLastValidDouble(doc.getElementsByTagName("d:BC_10YEAR"));

        if (twoYearYield == null || tenYearYield == null) {
            throw new RuntimeException("No valid 2Y/10Y entries in current-month XML (likely month rollover).");
        }

        return buildMetrics(twoYearYield, tenYearYield);
    }

    private double fetchFredLatest(String seriesId) throws Exception {
        LocalDate startDate = LocalDate.now().minusDays(30);
        String url = "https://fred.stlouisfed.org/graph/fredgraph.csv?id=" + seriesId + "&cosd=" + startDate;

        HttpResponse<String> response = sendRequest(url, "text/csv, text/plain;q=0.9, */*;q=0.8");
        String body = response.body().replace("\uFEFF", "").trim();

        if (response.statusCode() != 200 || body.startsWith("<")) {
            throw new RuntimeException("FRED " + seriesId + " HTTP " + response.statusCode() + ": " + preview(body));
        }

        String[] lines = body.split("\\r?\\n");
        for (int i = lines.length - 1; i >= 1; i--) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;

            String[] cols = line.split(",");
            if (cols.length < 2) continue;

            String val = cols[1].trim();
            if (!val.isEmpty() && !val.equals(".")) {
                try {
                    return Double.parseDouble(val);
                } catch (NumberFormatException ignored) {
                }
            }
        }

        throw new RuntimeException("No valid numeric observations in FRED " + seriesId + " CSV.");
    }

    private HttpResponse<String> sendRequest(String url, String acceptHeader) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("User-Agent", USER_AGENT)
                .header("Accept", acceptHeader)
                .header("Accept-Language", "en-US,en;q=0.9")
                .GET()
                .build();

        return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private Double extractLastValidDouble(NodeList nodes) {
        for (int i = nodes.getLength() - 1; i >= 0; i--) {
            String text = nodes.item(i).getTextContent();
            if (text != null && !text.isBlank()) {
                try {
                    return Double.parseDouble(text.trim());
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return null;
    }

    private List<MarketMetric> buildMetrics(double twoYearYield, double tenYearYield) {
        double yieldSpread = Math.round((tenYearYield - twoYearYield) * 100.0) / 100.0;

        List<MarketMetric> metrics = new ArrayList<>();
        metrics.add(new MarketMetric("2Y Treasury Yield", twoYearYield, 0.0, 0, MetricCategory.CAPITAL_FLOWS));
        metrics.add(new MarketMetric("10Y Treasury Yield", tenYearYield, 0.0, 0, MetricCategory.CAPITAL_FLOWS));
        metrics.add(new MarketMetric("10s2s Yield Curve Spread", yieldSpread, 0.0, 0, MetricCategory.CAPITAL_FLOWS));
        return metrics;
    }

    private String preview(String body) {
        String clean = body.replaceAll("\\s+", " ");
        return clean.substring(0, Math.min(200, clean.length()));
    }
}