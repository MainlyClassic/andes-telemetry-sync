package com.example.telemetry.domain.model;

import java.time.Instant;
import java.util.Objects;

public record TrackPoint(
        double latitude,
        double longitude,
        double elevationMeters,
        Instant timestamp
) {
    public TrackPoint {
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException("Latitude must be finite and within [-90, 90]: " + latitude);
        }
        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Longitude must be finite and within [-180, 180]: " + longitude);
        }
        if (!Double.isFinite(elevationMeters)) {
            throw new IllegalArgumentException("Elevation must be a finite number: " + elevationMeters);
        }
        Objects.requireNonNull(timestamp, "Timestamp must not be null");
    }
}
