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
import java.time.Year;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
public class TreasuryYieldService {

    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36";
    private static final DateTimeFormatter CSV_DATE_FORMAT = DateTimeFormatter.ofPattern("M/d/yyyy");

    private final HttpClient httpClient;
    private volatile List<MarketMetric> lastKnownYields;

    public TreasuryYieldService() {
        this.httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    public List<MarketMetric> fetchLatestYields() throws Exception {
        int currentYear = Year.now().getValue();
        Exception lastError = null;

        // Check current year first, then previous year (handles Jan 1 rollover)
        for (int year : new int[]{currentYear, currentYear - 1}) {
            try {
                List<MarketMetric> metrics = fetchFromXml(year);
                this.lastKnownYields = metrics;
                return metrics;
            } catch (Exception xmlEx) {
                System.err.println("[Treasury XML Warning] " + year + " failed: " + xmlEx.getMessage());
                lastError = xmlEx;
            }

            try {
                List<MarketMetric> metrics = fetchFromCsv(year);
                this.lastKnownYields = metrics;
                return metrics;
            } catch (Exception csvEx) {
                System.err.println("[Treasury CSV Warning] " + year + " failed: " + csvEx.getMessage());
                lastError = csvEx;
            }
        }

        if (lastKnownYields != null) {
            System.err.println("[Treasury Fallback] Returning cached yields after upstream error.");
            return new ArrayList<>(lastKnownYields);
        }

        throw new RuntimeException("All Treasury yield feeds failed: " + (lastError != null ? lastError.getMessage() : "unknown error"), lastError);
    }

    private List<MarketMetric> fetchFromXml(int year) throws Exception {
        String url = "https://home.treasury.gov/resource-center/data-chart-center/interest-rates/pages/xml"
                + "?data=daily_treasury_yield_curve&field_tdr_date_value=" + year;

        HttpResponse<String> response = sendRequest(url, "application/xml, text/xml;q=0.9, */*;q=0.8");
        String body = response.body().replace("\uFEFF", "").trim();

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
            throw new RuntimeException("No valid 2Y/10Y nodes found in Treasury XML for " + year);
        }

        return buildMetrics(twoYearYield, tenYearYield);
    }

    private List<MarketMetric> fetchFromCsv(int year) throws Exception {
        String url = "https://home.treasury.gov/resource-center/data-chart-center/interest-rates/daily-treasury-rates.csv/"
                + year + "/all?type=daily_treasury_yield_curve";

        HttpResponse<String> response = sendRequest(url, "text/csv, text/plain;q=0.9, */*;q=0.8");
        String body = response.body().replace("\uFEFF", "").trim();

        if (response.statusCode() != 200 || body.startsWith("<")) {
            throw new RuntimeException("HTTP " + response.statusCode() + " non-CSV response: " + preview(body));
        }

        String[] lines = body.split("\\r?\\n");
        if (lines.length < 2) {
            throw new RuntimeException("Treasury CSV returned no data rows for " + year);
        }

        String[] headers = lines[0].split(",");
        int dateIdx = -1, twoYrIdx = -1, tenYrIdx = -1;
        for (int i = 0; i < headers.length; i++) {
            String col = headers[i].replace("\"", "").trim();
            if (col.equalsIgnoreCase("Date")) dateIdx = i;
            else if (col.equalsIgnoreCase("2 Yr")) twoYrIdx = i;
            else if (col.equalsIgnoreCase("10 Yr")) tenYrIdx = i;
        }

        if (dateIdx == -1 || twoYrIdx == -1 || tenYrIdx == -1) {
            throw new RuntimeException("Unexpected CSV headers: " + lines[0]);
        }

        LocalDate latestDate = null;
        Double latestTwoYear = null;
        Double latestTenYear = null;

        for (int i = 1; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) continue;

            String[] cols = line.split(",");
            if (cols.length <= Math.max(twoYrIdx, tenYrIdx)) continue;

            try {
                LocalDate rowDate = LocalDate.parse(cols[dateIdx].replace("\"", "").trim(), CSV_DATE_FORMAT);
                double twoYr = Double.parseDouble(cols[twoYrIdx].replace("\"", "").trim());
                double tenYr = Double.parseDouble(cols[tenYrIdx].replace("\"", "").trim());

                if (latestDate == null || rowDate.isAfter(latestDate)) {
                    latestDate = rowDate;
                    latestTwoYear = twoYr;
                    latestTenYear = tenYr;
                }
            } catch (Exception ignored) {
                // Skip holiday/partial rows
            }
        }

        if (latestTwoYear == null || latestTenYear == null) {
            throw new RuntimeException("No valid 2Y/10Y rows found in Treasury CSV for " + year);
        }

        return buildMetrics(latestTwoYear, latestTenYear);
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