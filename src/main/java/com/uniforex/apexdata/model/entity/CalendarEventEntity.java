package com.uniforex.apexdata.model.entity;

import com.uniforex.apexdata.model.MetricCategory;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "calendar_events")
public class CalendarEventEntity {

    @Id
    @Column(name = "id", length = 120)
    private String id; // e.g. "USD:GDP (QoQ)" or "EUR:GDP (QoQ)"

    @Column(name = "currency", length = 10, nullable = false)
    private String currency;

    @Column(name = "metric_name", length = 100, nullable = false)
    private String metricName;

    @Column(name = "actual_value")
    private Double actualValue;

    @Column(name = "estimate_value")
    private Double estimateValue;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", length = 50)
    private MetricCategory category;

    @Column(name = "last_updated")
    private LocalDateTime lastUpdated;

    public CalendarEventEntity() {}

    // Backward-compatible constructor (defaults to USD)
    public CalendarEventEntity(String metricName, Double actualValue, Double estimateValue, MetricCategory category) {
        this("USD", metricName, actualValue, estimateValue, category);
    }

    public CalendarEventEntity(String currency, String metricName, Double actualValue, Double estimateValue, MetricCategory category) {
        this.currency = currency.toUpperCase();
        this.metricName = metricName;
        this.id = this.currency + ":" + metricName;
        this.actualValue = actualValue;
        this.estimateValue = estimateValue;
        this.category = category;
    }

    @PrePersist
    @PreUpdate
    protected void onUpdate() {
        lastUpdated = LocalDateTime.now();
    }

    public String getId() { return id; }
    public String getCurrency() { return currency; }
    public String getMetricName() { return metricName; }
    public Double getActualValue() { return actualValue; }
    public Double getEstimateValue() { return estimateValue; }
    public MetricCategory getCategory() { return category; }
    public LocalDateTime getLastUpdated() { return lastUpdated; }
}