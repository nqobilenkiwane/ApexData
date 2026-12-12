package com.uniforex.apexdata.model.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "cot_reports",
        uniqueConstraints = @UniqueConstraint(name = "uq_cot_symbol_date", columnNames = {"symbol", "report_date"})
)
public class CotReportEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20)
    private String symbol;

    @Column(name = "contract_code", nullable = false, length = 20)
    private String contractCode;

    @Column(name = "report_date", nullable = false)
    private LocalDate reportDate;

    @Column(name = "noncomm_long", nullable = false)
    private Long noncommLong;

    @Column(name = "noncomm_short", nullable = false)
    private Long noncommShort;

    @Column(name = "net_position", nullable = false)
    private Long netPosition;

    @Column(name = "long_pct", nullable = false, precision = 6, scale = 2)
    private BigDecimal longPct;

    @Column(name = "open_interest")
    private Long openInterest;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public String getContractCode() { return contractCode; }
    public void setContractCode(String contractCode) { this.contractCode = contractCode; }

    public LocalDate getReportDate() { return reportDate; }
    public void setReportDate(LocalDate reportDate) { this.reportDate = reportDate; }

    public Long getNoncommLong() { return noncommLong; }
    public void setNoncommLong(Long noncommLong) { this.noncommLong = noncommLong; }

    public Long getNoncommShort() { return noncommShort; }
    public void setNoncommShort(Long noncommShort) { this.noncommShort = noncommShort; }

    public Long getNetPosition() { return netPosition; }
    public void setNetPosition(Long netPosition) { this.netPosition = netPosition; }

    public BigDecimal getLongPct() { return longPct; }
    public void setLongPct(BigDecimal longPct) { this.longPct = longPct; }

    public Long getOpenInterest() { return openInterest; }
    public void setOpenInterest(Long openInterest) { this.openInterest = openInterest; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}