package com.example.telemetry.domain.model;

import java.util.Objects;

public record PointAnomaly(
        int originalIndex,
        TrackPoint point,
        AnomalyReason reason,
        double measuredValue,
        double thresholdValue
) {
    public PointAnomaly {
        if (originalIndex < 0) {
            throw new IllegalArgumentException("originalIndex must be non-negative: " + originalIndex);
        }
        Objects.requireNonNull(point, "point must not be null");
        Objects.requireNonNull(reason, "reason must not be null");
        if (!Double.isFinite(measuredValue)) {
            throw new IllegalArgumentException("measuredValue must be finite");
        }
        if (!Double.isFinite(thresholdValue) || thresholdValue < 0.0) {
            throw new IllegalArgumentException("thresholdValue must be finite and non-negative");
        }
    }
}
