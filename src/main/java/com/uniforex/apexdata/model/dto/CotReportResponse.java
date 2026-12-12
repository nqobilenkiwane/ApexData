package com.uniforex.apexdata.model.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CotReportResponse(
        String symbol,
        LocalDate reportDate,
        long longContracts,
        long shortContracts,
        long deltaLong,
        long deltaShort,
        BigDecimal longPct,
        BigDecimal shortPct,
        BigDecimal netChangePct,
        long netPosition,
        Long openInterest,
        Long deltaOpenInterest
) {}