package com.uniforex.apexdata.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.uniforex.apexdata.MarketDataClient;
import com.uniforex.apexdata.model.MarketMetric;
import com.uniforex.apexdata.model.MetricCategory;
import com.uniforex.apexdata.model.dto.CotReportResponse;
import com.uniforex.apexdata.model.entity.CotReportEntity;
import com.uniforex.apexdata.repository.CotReportRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CftcService {

    private final MarketDataClient client;
    private final ObjectMapper mapper;
    private final HttpClient httpClient;
    private final CotReportRepository cotReportRepository;

    // LinkedHashMap preserves a consistent symbol order across summary responses
    private static final Map<String, String> SYMBOL_TO_CONTRACT_CODE = new LinkedHashMap<>();
    static {
        SYMBOL_TO_CONTRACT_CODE.put("DXY", "098662");
        SYMBOL_TO_CONTRACT_CODE.put("EUR", "099741");
        SYMBOL_TO_CONTRACT_CODE.put("GBP", "096742");
        SYMBOL_TO_CONTRACT_CODE.put("NAS100", "20974%2B");
        SYMBOL_TO_CONTRACT_CODE.put("US30", "12460%2B");
        SYMBOL_TO_CONTRACT_CODE.put("SPX", "13874A");
        SYMBOL_TO_CONTRACT_CODE.put("RUT", "239742");
        SYMBOL_TO_CONTRACT_CODE.put("XAUUSD", "088691");
        SYMBOL_TO_CONTRACT_CODE.put("XAGUSD", "084691");
    }

    public CftcService(
            MarketDataClient client,
            ObjectMapper mapper,
            CotReportRepository cotReportRepository
    ) {
        this.client = client;
        this.mapper = mapper;
        this.httpClient = HttpClient.newHttpClient();
        this.cotReportRepository = cotReportRepository;
    }

    public List<MarketMetric> fetchInstitutionalData() {
        return fetchCotMetrics("USD", "098662");
    }

    public List<MarketMetric> fetchEurInstitutionalData() {
        return fetchCotMetrics("EUR", "099741");
    }

    public List<MarketMetric> fetchGbpInstitutionalData() {
        return fetchCotMetrics("GBP", "096742");
    }

    public List<MarketMetric> fetchGoldInstitutionalData() {
        return fetchCotMetrics("088691");
    }

    public List<MarketMetric> fetchNasdaqInstitutionalData() {
        return fetchCotMetrics("20974%2B");
    }

    public List<MarketMetric> fetchDowInstitutionalData() {
        return fetchCotMetrics("12460%2B");
    }

    public List<MarketMetric> fetchSilverInstitutionalData() {
        return fetchCotMetrics("084691");
    }

    public List<MarketMetric> fetchSp500InstitutionalData() {
        return fetchCotMetrics("13874A");
    }

    public List<MarketMetric> fetchRussell2000InstitutionalData() {
        return fetchCotMetrics("239742");
    }

    private List<MarketMetric> fetchCotMetrics(String contractCode) {
        return fetchCotMetrics("USD", contractCode);
    }

    private List<MarketMetric> fetchCotMetrics(String currency, String contractCode) {
        try {
            String url = "https://publicreporting.cftc.gov/resource/6dca-aqww.json?cftc_contract_market_code="
                    + contractCode + "&$order=report_date_as_yyyy_mm_dd%20DESC&$limit=2";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode root = mapper.readTree(response.body());

            // Null check and ensure it is a valid array returned from the CFTC API
            if (root == null || !root.isArray() || root.size() < 2) {
                System.err.println("[WARNING] fetchCotMetrics: Invalid or insufficient data returned for code " + contractCode + ". Returning empty list to prevent pipeline crash.");
                return Collections.emptyList();
            }

            JsonNode currentWeek = root.get(0);
            if (currentWeek == null || !currentWeek.has("noncomm_positions_long_all")) {
                System.err.println("[WARNING] fetchCotMetrics: Missing expected fields for code " + contractCode);
                return Collections.emptyList();
            }

            double currentLong = currentWeek.get("noncomm_positions_long_all").asDouble();
            double currentShort = currentWeek.get("noncomm_positions_short_all").asDouble();
            double currentNet = currentLong - currentShort;
            double currentLongPercentage = (currentLong / (currentLong + currentShort)) * 100.0;

            JsonNode previousWeek = root.get(1);
            double prevLong = previousWeek.get("noncomm_positions_long_all").asDouble();
            double prevShort = previousWeek.get("noncomm_positions_short_all").asDouble();
            double previousNet = prevLong - prevShort;

            return Arrays.asList(
                    new MarketMetric(currency, "COT Net Positioning", currentNet, 0.0, 0, MetricCategory.INSTITUTIONAL_ACTIVITY),
                    new MarketMetric(currency, "COT WoW Delta", currentNet, previousNet, 0, MetricCategory.INSTITUTIONAL_ACTIVITY),
                    new MarketMetric(currency, "COT Long Percentage", currentLongPercentage, 0.0, 0, MetricCategory.INSTITUTIONAL_ACTIVITY)
            );

        } catch (Exception e) {
            System.err.println("[ERROR] fetchCotMetrics failed for code " + contractCode + ": " + e.getMessage());
            return Collections.emptyList();
        }
    }

    public GoldCotData fetchGoldCotData() {
        try {
            String url = "https://publicreporting.cftc.gov/resource/6dca-aqww.json?cftc_contract_market_code=088691&$order=report_date_as_yyyy_mm_dd%20DESC&$limit=2";

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JsonNode root = mapper.readTree(response.body());

            if (root == null || !root.isArray() || root.size() < 2) {
                System.err.println("[WARNING] fetchGoldCotData: Invalid CFTC data returned from Socrata API. Returning zero-value fallback data.");
                return new GoldCotData(0, 0, 0);
            }

            JsonNode currentWeek = root.get(0);
            long currentLong = currentWeek.get("noncomm_positions_long_all").asLong();
            long currentShort = currentWeek.get("noncomm_positions_short_all").asLong();

            JsonNode previousWeek = root.get(1);
            long prevLong = previousWeek.get("noncomm_positions_long_all").asLong();
            long prevShort = previousWeek.get("noncomm_positions_short_all").asLong();
            long previousNet = prevLong - prevShort;

            return new GoldCotData(currentLong, currentShort, previousNet);

        } catch (Exception e) {
            System.err.println("[ERROR] fetchGoldCotData failed: " + e.getMessage());
            return new GoldCotData(0, 0, 0);
        }
    }

    public void syncHistoricalCotReports(int weeksLimit) {
        int safeLimit = Math.max(1, Math.min(weeksLimit, 208));

        for (Map.Entry<String, String> entry : SYMBOL_TO_CONTRACT_CODE.entrySet()) {
            String symbol = entry.getKey();
            String encodedCode = entry.getValue();
            String cleanCode = encodedCode.replace("%2B", "+");

            try {
                String url = "https://publicreporting.cftc.gov/resource/6dca-aqww.json?cftc_contract_market_code="
                        + encodedCode + "&$order=report_date_as_yyyy_mm_dd%20DESC&$limit=" + safeLimit;

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(url))
                        .GET()
                        .build();

                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                JsonNode root = mapper.readTree(response.body());

                if (root == null || !root.isArray()) {
                    System.err.println("[WARNING] syncHistoricalCotReports: Invalid response for " + symbol);
                    continue;
                }

                for (JsonNode week : root) {
                    if (week == null
                            || !week.has("report_date_as_yyyy_mm_dd")
                            || !week.has("noncomm_positions_long_all")
                            || !week.has("noncomm_positions_short_all")) {
                        continue;
                    }

                    String rawDate = week.get("report_date_as_yyyy_mm_dd").asText();
                    LocalDate reportDate = LocalDate.parse(rawDate.substring(0, Math.min(10, rawDate.length())));

                    long longs = week.get("noncomm_positions_long_all").asLong();
                    long shorts = week.get("noncomm_positions_short_all").asLong();
                    long netPosition = longs - shorts;

                    Long openInterest = (week.has("open_interest_all") && !week.get("open_interest_all").isNull())
                            ? week.get("open_interest_all").asLong()
                            : null;

                    long total = longs + shorts;
                    BigDecimal longPct = total > 0
                            ? BigDecimal.valueOf((longs * 100.0) / total).setScale(2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

                    CotReportEntity entity = cotReportRepository
                            .findBySymbolAndReportDate(symbol, reportDate)
                            .orElseGet(CotReportEntity::new);

                    entity.setSymbol(symbol);
                    entity.setContractCode(cleanCode);
                    entity.setReportDate(reportDate);
                    entity.setNoncommLong(longs);
                    entity.setNoncommShort(shorts);
                    entity.setNetPosition(netPosition);
                    entity.setLongPct(longPct);
                    entity.setOpenInterest(openInterest);

                    cotReportRepository.save(entity);
                }
            } catch (Exception e) {
                System.err.println("[ERROR] syncHistoricalCotReports failed for " + symbol + ": " + e.getMessage());
            }
        }
    }

    public List<CotReportResponse> getCotHistory(String symbol, int limit) {
        String normalizedSymbol = symbol == null ? "XAUUSD" : symbol.trim().toUpperCase();
        int safeLimit = Math.max(1, Math.min(limit, 156));

        // Pull one extra row so the oldest returned week still gets a week-over-week delta
        List<CotReportEntity> rows = cotReportRepository.findBySymbolOrderByReportDateDesc(
                normalizedSymbol,
                PageRequest.of(0, safeLimit + 1)
        );

        List<CotReportResponse> responses = new ArrayList<>();
        int countToReturn = Math.min(rows.size(), safeLimit);

        for (int i = 0; i < countToReturn; i++) {
            CotReportEntity curr = rows.get(i);
            CotReportEntity prev = (i + 1 < rows.size()) ? rows.get(i + 1) : null;

            long deltaLong = (prev != null) ? curr.getNoncommLong() - prev.getNoncommLong() : 0L;
            long deltaShort = (prev != null) ? curr.getNoncommShort() - prev.getNoncommShort() : 0L;

            BigDecimal longPct = curr.getLongPct() != null
                    ? curr.getLongPct().setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            BigDecimal shortPct = BigDecimal.valueOf(100).subtract(longPct).setScale(2, RoundingMode.HALF_UP);

            BigDecimal netChangePct = (prev != null && prev.getLongPct() != null)
                    ? longPct.subtract(prev.getLongPct().setScale(2, RoundingMode.HALF_UP)).setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            Long openInterest = curr.getOpenInterest();
            Long deltaOpenInterest = (prev != null && openInterest != null && prev.getOpenInterest() != null)
                    ? openInterest - prev.getOpenInterest()
                    : null;

            responses.add(new CotReportResponse(
                    curr.getSymbol(),
                    curr.getReportDate(),
                    curr.getNoncommLong(),
                    curr.getNoncommShort(),
                    deltaLong,
                    deltaShort,
                    longPct,
                    shortPct,
                    netChangePct,
                    curr.getNetPosition(),
                    openInterest,
                    deltaOpenInterest
            ));
        }

        return responses;
    }

    public List<CotReportResponse> getCotSummary() {
        List<CotReportResponse> summary = new ArrayList<>();

        for (String symbol : SYMBOL_TO_CONTRACT_CODE.keySet()) {
            List<CotReportResponse> latest = getCotHistory(symbol, 1);
            if (!latest.isEmpty()) {
                summary.add(latest.get(0));
            }
        }

        summary.sort((a, b) -> b.longPct().compareTo(a.longPct()));
        return summary;
    }

    public record GoldCotData(long nonCommercialLongs, long nonCommercialShorts, long previousNetPosition) {}
}