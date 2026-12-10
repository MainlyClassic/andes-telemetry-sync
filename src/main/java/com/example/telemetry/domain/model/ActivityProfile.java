package com.example.telemetry.domain.model;

import java.util.Locale;

public enum ActivityProfile {
    HIKING(6.0, 1.5),
    TRAIL_RUNNING(12.0, 2.5),
    CYCLING(35.0, 5.0);

    private final double maxSpeedMps;
    private final double maxVerticalRateMps;

    ActivityProfile(double maxSpeedMps, double maxVerticalRateMps) {
        this.maxSpeedMps = maxSpeedMps;
        this.maxVerticalRateMps = maxVerticalRateMps;
    }

    public double maxSpeedMps() {
        return maxSpeedMps;
    }

    public double maxVerticalRateMps() {
        return maxVerticalRateMps;
    }

    public static ActivityProfile fromString(String rawProfile) {
        if (rawProfile == null || rawProfile.isBlank()) {
            throw new IllegalArgumentException("Activity profile must not be null or blank");
        }
        String normalized = rawProfile.trim()
                .toUpperCase(Locale.ROOT)
                .replace('-', '_');
        try {
            return ActivityProfile.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Unknown activity profile: '" + rawProfile + "'", ex);
        }
    }
}
