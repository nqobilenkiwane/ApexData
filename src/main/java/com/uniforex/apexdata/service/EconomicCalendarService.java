package com.uniforex.apexdata.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.uniforex.apexdata.model.MarketMetric;
import com.uniforex.apexdata.model.MetricCategory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class EconomicCalendarService {

    private static final List<String> TARGET_COUNTRIES = List.of(
            "united states",
            "euro zone",
            "germany",
            "united kingdom"
    );

    private final HttpClient httpClient;
    private final ObjectMapper mapper;
    private final String apifyToken;

    public EconomicCalendarService(ObjectMapper mapper, @Value("${apify.token}") String apifyToken) {
        this.httpClient = HttpClient.newHttpClient();
        this.mapper = mapper;
        this.apifyToken = apifyToken;
    }

    public List<MarketMetric> fetchLiveCalendarEvents() throws Exception {
        Map<String, MarketMetric> uniqueMetrics = new HashMap<>();

        LocalDate today = LocalDate.now();
        String fromDate = today.minusDays(5).format(DateTimeFormatter.ISO_LOCAL_DATE);
        String toDate = today.plusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE);

        for (String country : TARGET_COUNTRIES) {
            System.out.println("[SYSTEM] Fetching Investing.com calendar for: " + country);
            JsonNode events = fetchCountryEvents(country, fromDate, toDate);

            for (JsonNode node : events) {
                String currency = node.path("currency").asText("").toUpperCase();
                String title = node.path("event").asText("").toLowerCase().trim();
                String actualText = cleanString(node.path("actual").asText(""));
                String forecastText = cleanString(node.path("forecast").asText(""));

                if (actualText.isEmpty() || actualText.equals("-") || actualText.equals("null")) {
                    continue;
                }

                double actual = parseValue(actualText);
                double estimate = (forecastText.isEmpty() || forecastText.equals("-") || forecastText.equals("null"))
                        ? actual : parseValue(forecastText);

                if ("USD".equals(currency) && "united states".equals(country)) {
                    parseUsdMetric(uniqueMetrics, node, title, actual, estimate, today);
                } else if ("EUR".equals(currency)) {
                    parseEurMetric(uniqueMetrics, country, title, actual, estimate);
                } else if ("GBP".equals(currency) && "united kingdom".equals(country)) {
                    parseGbpMetric(uniqueMetrics, title, actual, estimate);
                }
            }
        }

        System.out.println("[SYSTEM] Calendar parsed successfully. Total metrics captured: " + uniqueMetrics.size());
        return new ArrayList<>(uniqueMetrics.values());
    }

    private JsonNode fetchCountryEvents(String country, String fromDate, String toDate) throws Exception {
        String apifyUrl = "https://api.apify.com/v2/actors/aaSpP7M39TUNh1Xto/run-sync-get-dataset-items?token=" + apifyToken;

        String jsonInputBody = "{\n" +
                "  \"country\": \"" + country + "\",\n" +
                "  \"fromDate\": \"" + fromDate + "\",\n" +
                "  \"importances\": \"\",\n" +
                "  \"timeFilter\": \"time_only\",\n" +
                "  \"toDate\": \"" + toDate + "\"\n" +
                "}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(apifyUrl))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(jsonInputBody))
                .build();

        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

        if (response.statusCode() != 201 && response.statusCode() != 200) {
            throw new RuntimeException("Apify error (" + country + "): " + response.statusCode() + " - " + response.body());
        }

        JsonNode events = mapper.readTree(response.body());
        if (events == null || !events.isArray()) {
            throw new Exception("Apify returned invalid or empty dataset for: " + country);
        }
        return events;
    }

    private void parseUsdMetric(Map<String, MarketMetric> map, JsonNode node, String title,
                                double actual, double estimate, LocalDate today) {
        if (title.contains("adp") && title.contains("employment") && !title.contains("weekly")) {
            putMetric(map, "USD", "ADP Private Employment", actual, estimate, MetricCategory.JOB_MARKET);
        } else if ((title.contains("nonfarm payrolls") || title.contains("non-farm employment change")) && !title.contains("private")) {
            putMetric(map, "USD", "NFP (Jobs)", actual, estimate, MetricCategory.JOB_MARKET);
        } else if (title.contains("unemployment rate")) {
            putMetric(map, "USD", "Unemployment Rate", actual, estimate, MetricCategory.JOB_MARKET);
        } else if (title.contains("retail sales") && !title.contains("core") && !title.contains("ex ") && !title.contains("control") && !title.contains("(yoy)")) {
            putMetric(map, "USD", "Retail Sales (MoM)", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if ((title.contains("unemployment claims") || title.contains("jobless claims")) && !title.contains("4-week") && !title.contains("continuing")) {
            putMetric(map, "USD", "Initial Jobless Claims", actual, estimate, MetricCategory.JOB_MARKET);
        } else if (title.contains("ppi") && !title.contains("core") && !title.contains("ex") && (title.contains("(mom)") || title.contains("m/m"))) {
            putMetric(map, "USD", "PPI (MoM)", actual, estimate, MetricCategory.INFLATION);
        } else if (title.contains("average hourly earnings") || (title.contains("wage") && title.contains("m/m"))) {
            putMetric(map, "USD", "Wage Growth (MoM)", actual, estimate, MetricCategory.INFLATION);
        } else if (title.contains("core pce price index") && (title.contains("(mom)") || title.contains("m/m"))) {
            putMetric(map, "USD", "Core PCE (MoM)", actual, estimate, MetricCategory.INFLATION);
        } else if (title.contains("industrial production") && (title.contains("(mom") || title.contains("m/m"))) {
            putMetric(map, "USD", "Industrial Production (MoM)", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if ((title.contains("michigan consumer sentiment") || title.contains("uom consumer sentiment")) && !title.contains("final")) {
            String eventDateStr = node.path("date").asText("");
            int dayOfMonth = today.getDayOfMonth();
            try {
                if (!eventDateStr.isEmpty()) {
                    dayOfMonth = LocalDate.parse(eventDateStr.substring(0, 10)).getDayOfMonth();
                }
            } catch (Exception ignored) {}

            if (dayOfMonth <= 16) {
                putMetric(map, "USD", "Prelim UoM Consumer Sentiment", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
            }
        } else if (title.contains("ism manufacturing pmi")) {
            putMetric(map, "USD", "ISM Manufacturing PMI", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("ism services pmi") || title.contains("ism non-manufacturing pmi")) {
            putMetric(map, "USD", "ISM Services PMI", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("jolts")) {
            putMetric(map, "USD", "JOLTS Job Openings", actual, estimate, MetricCategory.JOB_MARKET);
        } else if (title.contains("cpi") && !title.contains("core") && (title.contains("(yoy)") || title.contains("y/y") || title.contains("annual"))) {
            putMetric(map, "USD", "CPI (YoY)", actual, estimate, MetricCategory.INFLATION);
        } else if ((title.contains("gdp (qoq)") || title.contains("gdp q/q"))
                && !title.contains("price index") && !title.contains("sales") && !title.contains("gdpnow")) {
            putMetric(map, "USD", "GDP (QoQ)", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        }
    }

    private void parseEurMetric(Map<String, MarketMetric> map, String country, String title,
                                double actual, double estimate) {
        // Germany-only proxy metric
        if ("germany".equals(country)) {
            if (title.contains("german unemployment change")) {
                putMetric(map, "EUR", "German Unemployment Change", actual, estimate, MetricCategory.JOB_MARKET);
            }
            return;
        }

        // Euro Zone metrics (12 events)
        if (title.contains("services pmi")) {
            putMetric(map, "EUR", "HCOB Services PMI", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("manufacturing pmi")) {
            putMetric(map, "EUR", "HCOB Manufacturing PMI", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if ((title.contains("gdp (qoq)") || title.contains("gdp q/q")) && !title.contains("price")) {
            putMetric(map, "EUR", "GDP (QoQ)", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("retail sales") && (title.contains("(mom)") || title.contains("m/m"))) {
            putMetric(map, "EUR", "Retail Sales (MoM)", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("consumer confidence")) {
            putMetric(map, "EUR", "Consumer Confidence", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("industrial production") && (title.contains("(mom)") || title.contains("m/m"))) {
            putMetric(map, "EUR", "Industrial Production (MoM)", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("unemployment rate")) {
            putMetric(map, "EUR", "Unemployment Rate", actual, estimate, MetricCategory.JOB_MARKET);
        } else if (title.contains("employment change") && (title.contains("(qoq)") || title.contains("q/q"))) {
            putMetric(map, "EUR", "Employment Change (QoQ)", actual, estimate, MetricCategory.JOB_MARKET);
        } else if (title.contains("core cpi") && (title.contains("(yoy)") || title.contains("y/y"))) {
            putMetric(map, "EUR", "Core CPI (YoY)", actual, estimate, MetricCategory.INFLATION);
        } else if (title.contains("cpi") && !title.contains("core") && (title.contains("(yoy)") || title.contains("y/y"))) {
            putMetric(map, "EUR", "CPI (YoY)", actual, estimate, MetricCategory.INFLATION);
        } else if (title.contains("ppi") && !title.contains("core") && (title.contains("(mom)") || title.contains("m/m"))) {
            putMetric(map, "EUR", "PPI (MoM)", actual, estimate, MetricCategory.INFLATION);
        } else if (title.contains("wages") && (title.contains("(yoy)") || title.contains("y/y"))) {
            putMetric(map, "EUR", "Wages in Euro Zone (YoY)", actual, estimate, MetricCategory.INFLATION);
        }
    }

    private void parseGbpMetric(Map<String, MarketMetric> map, String title,
                                double actual, double estimate) {
        // Economic Growth (6)
        if (title.contains("services pmi") && !title.contains("composite")) {
            putMetric(map, "GBP", "Services PMI", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("manufacturing pmi")) {
            putMetric(map, "GBP", "Manufacturing PMI", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if ((title.contains("gdp (qoq)") || title.contains("gdp q/q"))
                && !title.contains("price") && !title.contains("3m")) {
            putMetric(map, "GBP", "GDP (QoQ)", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("retail sales")
                && !title.contains("core") && !title.contains("brc") && !title.contains("cbi")
                && (title.contains("(mom)") || title.contains("m/m") || title.contains(" mom"))) {
            putMetric(map, "GBP", "Retail Sales (MoM)", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("gfk consumer confidence")) {
            putMetric(map, "GBP", "GfK Consumer Confidence", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        } else if (title.contains("industrial production")
                && (title.contains("(mom)") || title.contains("m/m") || title.contains(" mom"))) {
            putMetric(map, "GBP", "Industrial Production (MoM)", actual, estimate, MetricCategory.ECONOMIC_GROWTH);
        }
        // Job Market (3)
        else if (title.contains("unemployment rate")) {
            putMetric(map, "GBP", "Unemployment Rate", actual, estimate, MetricCategory.JOB_MARKET);
        } else if (title.contains("claimant count change")) {
            putMetric(map, "GBP", "Claimant Count Change", actual, estimate, MetricCategory.JOB_MARKET);
        } else if (title.contains("employment change")) {
            putMetric(map, "GBP", "Employment Change", actual, estimate, MetricCategory.JOB_MARKET);
        }
        // Inflation (4)
        else if (title.contains("core cpi") && (title.contains("(yoy)") || title.contains("y/y"))) {
            putMetric(map, "GBP", "Core CPI (YoY)", actual, estimate, MetricCategory.INFLATION);
        } else if (title.contains("cpi") && !title.contains("core") && !title.contains("harmonized")
                && (title.contains("(yoy)") || title.contains("y/y"))) {
            putMetric(map, "GBP", "CPI (YoY)", actual, estimate, MetricCategory.INFLATION);
        } else if (title.contains("ppi") && title.contains("output") && !title.contains("core")
                && (title.contains("(mom)") || title.contains("m/m") || title.contains(" mom"))) {
            putMetric(map, "GBP", "PPI Output (MoM)", actual, estimate, MetricCategory.INFLATION);
        } else if (title.contains("average earnings")
                && !title.contains("ex bonus") && !title.contains("ex-bonus") && !title.contains("excluding")) {
            putMetric(map, "GBP", "Average Earnings Index (3m/y)", actual, estimate, MetricCategory.INFLATION);
        }
    }

    private void putMetric(Map<String, MarketMetric> map, String currency, String name,
                           double actual, double estimate, MetricCategory category) {
        map.put(currency + ":" + name, new MarketMetric(currency, name, actual, estimate, 0, category));
    }

    private String cleanString(String input) {
        if (input == null) return "";
        return input.replace('\u00A0', ' ')
                .replace('\u2013', '-')
                .replace('\u2014', '-')
                .replace('\u2212', '-')
                .trim();
    }

    private double parseValue(String val) {
        if (val == null || val.isEmpty()) return 0.0;

        val = cleanString(val).replaceAll("<[^>]*>", "").replaceAll("[,%]", "").trim();
        double multiplier = 1.0;
        String lowerVal = val.toLowerCase();

        if (lowerVal.endsWith("k")) {
            multiplier = 1_000.0;
            val = lowerVal.replace("k", "");
        } else if (lowerVal.endsWith("m")) {
            multiplier = 1_000_000.0;
            val = lowerVal.replace("m", "");
        } else if (lowerVal.endsWith("b")) {
            multiplier = 1_000_000_000.0;
            val = lowerVal.replace("b", "");
        }

        try {
            return Double.parseDouble(val.trim()) * multiplier;
        } catch (NumberFormatException e) {
            System.err.println("[CALENDAR WARN] Could not parse numerical value from string: '" + val + "'");
            return 0.0;
        }
    }
}