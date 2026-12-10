package com.example.telemetry.domain.model;

import java.util.List;
import java.util.Objects;

public record FilterReport(
        GpxRoute cleanedRoute,
        List<PointAnomaly> anomalies
) {
    public FilterReport {
        Objects.requireNonNull(cleanedRoute, "cleanedRoute must not be null");
        Objects.requireNonNull(anomalies, "anomalies must not be null");
        anomalies = List.copyOf(anomalies);
    }

    public boolean hasAnomalies() {
        return !anomalies.isEmpty();
    }
}
