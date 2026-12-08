package com.example.telemetry.domain.model;

import java.util.List;
import java.util.Objects;

public record GpxRoute(
        String id,
        String name,
        List<TrackPoint> points
) {
    public GpxRoute {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Route id must not be blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Route name must not be blank");
        }
        Objects.requireNonNull(points, "Track points list must not be null");
        points = List.copyOf(points);
    }

    public boolean isEmpty() {
        return points.isEmpty();
    }
}
