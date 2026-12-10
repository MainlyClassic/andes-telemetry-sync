package com.example.telemetry.domain.service;

import com.example.telemetry.domain.model.ActivityProfile;
import com.example.telemetry.domain.model.AnomalyReason;
import com.example.telemetry.domain.model.FilterReport;
import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.PointAnomaly;
import com.example.telemetry.domain.model.TrackPoint;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

public final class GeodesicCalculator {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    // Umbrales por defecto equivalentes a ActivityProfile.CYCLING
    public static final double DEFAULT_MAX_SPEED_MPS = ActivityProfile.CYCLING.maxSpeedMps();
    public static final double DEFAULT_MAX_VERTICAL_RATE_MPS = ActivityProfile.CYCLING.maxVerticalRateMps();

    public double haversineDistanceMeters(TrackPoint p1, TrackPoint p2) {
        Objects.requireNonNull(p1, "First track point must not be null");
        Objects.requireNonNull(p2, "Second track point must not be null");

        double lat1Rad = Math.toRadians(p1.latitude());
        double lat2Rad = Math.toRadians(p2.latitude());
        double deltaLat = Math.toRadians(p2.latitude() - p1.latitude());
        double deltaLon = Math.toRadians(p2.longitude() - p1.longitude());

        double a = Math.sin(deltaLat / 2.0) * Math.sin(deltaLat / 2.0)
                + Math.cos(lat1Rad) * Math.cos(lat2Rad)
                * Math.sin(deltaLon / 2.0) * Math.sin(deltaLon / 2.0);

        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
        return EARTH_RADIUS_METERS * c;
    }

    public double totalDistanceMeters(GpxRoute route) {
        Objects.requireNonNull(route, "Route must not be null");
        List<TrackPoint> pts = route.points();
        if (pts.size() < 2) {
            return 0.0;
        }
        double total = 0.0;
        for (int i = 1; i < pts.size(); i++) {
            total += haversineDistanceMeters(pts.get(i - 1), pts.get(i));
        }
        return total;
    }

    public double totalElevationGainMeters(GpxRoute route) {
        Objects.requireNonNull(route, "Route must not be null");
        List<TrackPoint> pts = route.points();
        if (pts.size() < 2) {
            return 0.0;
        }
        double gain = 0.0;
        for (int i = 1; i < pts.size(); i++) {
            double diff = pts.get(i).elevationMeters() - pts.get(i - 1).elevationMeters();
            if (diff > 0.0) {
                gain += diff;
            }
        }
        return gain;
    }

    /**
     * Filtra anomalías de marca de tiempo, velocidad horizontal y tasa vertical,
     * devolviendo tanto la ruta depurada como el diagnóstico estructurado de cada punto descartado.
     */
    public FilterReport filterWithReport(GpxRoute route, ActivityProfile profile) {
        Objects.requireNonNull(route, "Route must not be null");
        Objects.requireNonNull(profile, "ActivityProfile must not be null");
        return filterWithReport(route, profile.maxSpeedMps(), profile.maxVerticalRateMps());
    }

    public FilterReport filterWithReport(GpxRoute route, double maxSpeedMps, double maxVerticalRateMps) {
        Objects.requireNonNull(route, "Route must not be null");
        if (!Double.isFinite(maxSpeedMps) || maxSpeedMps <= 0.0) {
            throw new IllegalArgumentException("maxSpeedMps must be positive and finite");
        }
        if (!Double.isFinite(maxVerticalRateMps) || maxVerticalRateMps <= 0.0) {
            throw new IllegalArgumentException("maxVerticalRateMps must be positive and finite");
        }

        List<TrackPoint> pts = route.points();
        if (pts.size() < 2) {
            return new FilterReport(route, List.of());
        }

        List<TrackPoint> validPoints = new ArrayList<>(pts.size());
        List<PointAnomaly> anomalies = new ArrayList<>();

        TrackPoint lastValid = pts.get(0);
        validPoints.add(lastValid);

        for (int i = 1; i < pts.size(); i++) {
            TrackPoint candidate = pts.get(i);
            long elapsedMillis = Duration.between(lastValid.timestamp(), candidate.timestamp()).toMillis();

            if (elapsedMillis <= 0) {
                double elapsedSeconds = elapsedMillis / 1000.0;
                anomalies.add(new PointAnomaly(
                        i,
                        candidate,
                        AnomalyReason.NON_MONOTONIC_TIMESTAMP,
                        elapsedSeconds,
                        0.0
                ));
                continue;
            }

            double elapsedSeconds = elapsedMillis / 1000.0;
            double horizontalDistance = haversineDistanceMeters(lastValid, candidate);
            double horizontalSpeed = horizontalDistance / elapsedSeconds;

            if (horizontalSpeed > maxSpeedMps) {
                anomalies.add(new PointAnomaly(
                        i,
                        candidate,
                        AnomalyReason.SPEED_SPIKE,
                        horizontalSpeed,
                        maxSpeedMps
                ));
                continue;
            }

            double verticalRate = Math.abs(candidate.elevationMeters() - lastValid.elevationMeters()) / elapsedSeconds;
            if (verticalRate > maxVerticalRateMps) {
                anomalies.add(new PointAnomaly(
                        i,
                        candidate,
                        AnomalyReason.ELEVATION_SPIKE,
                        verticalRate,
                        maxVerticalRateMps
                ));
                continue;
            }

            validPoints.add(candidate);
            lastValid = candidate;
        }

        GpxRoute cleanedRoute = new GpxRoute(route.id(), route.name(), validPoints);
        return new FilterReport(cleanedRoute, anomalies);
    }

    public GpxRoute filterAnomalies(GpxRoute route, ActivityProfile profile) {
        return filterWithReport(route, profile).cleanedRoute();
    }

    public GpxRoute filterAnomalies(GpxRoute route, double maxSpeedMps, double maxVerticalRateMps) {
        return filterWithReport(route, maxSpeedMps, maxVerticalRateMps).cleanedRoute();
    }

    public GpxRoute filterAnomalies(GpxRoute route) {
        return filterAnomalies(route, ActivityProfile.CYCLING);
    }

    /**
     * Simplifica una ruta mediante el algoritmo Ramer-Douglas-Peucker iterativo
     * preservando los extremos y los vértices cuya desviación perpendicular supere epsilonMeters.
     */
    public GpxRoute simplify(GpxRoute route, double epsilonMeters) {
        Objects.requireNonNull(route, "Route must not be null");
        if (!Double.isFinite(epsilonMeters) || epsilonMeters <= 0.0) {
            throw new IllegalArgumentException("epsilonMeters must be positive and finite: " + epsilonMeters);
        }

        List<TrackPoint> pts = route.points();
        int n = pts.size();
        if (n < 3) {
            return route;
        }

        boolean[] keep = new boolean[n];
        keep[0] = true;
        keep[n - 1] = true;

        Deque<int[]> stack = new ArrayDeque<>();
        stack.push(new int[]{0, n - 1});

        while (!stack.isEmpty()) {
            int[] range = stack.pop();
            int start = range[0];
            int end = range[1];

            if (end - start < 2) {
                continue;
            }

            TrackPoint segmentStart = pts.get(start);
            TrackPoint segmentEnd = pts.get(end);

            double maxDistance = -1.0;
            int maxIndex = -1;

            for (int i = start + 1; i < end; i++) {
                double distance = perpendicularDistanceMeters(pts.get(i), segmentStart, segmentEnd);
                if (distance > maxDistance) {
                    maxDistance = distance;
                    maxIndex = i;
                }
            }

            if (maxDistance > epsilonMeters && maxIndex != -1) {
                keep[maxIndex] = true;
                stack.push(new int[]{start, maxIndex});
                stack.push(new int[]{maxIndex, end});
            }
        }

        List<TrackPoint> simplified = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (keep[i]) {
                simplified.add(pts.get(i));
            }
        }

        return new GpxRoute(route.id(), route.name(), simplified);
    }

    private double perpendicularDistanceMeters(TrackPoint point, TrackPoint lineStart, TrackPoint lineEnd) {
        double refLatRad = Math.toRadians((lineStart.latitude() + lineEnd.latitude()) / 2.0);
        double cosRefLat = Math.cos(refLatRad);

        double bx = Math.toRadians(lineEnd.longitude() - lineStart.longitude()) * cosRefLat * EARTH_RADIUS_METERS;
        double by = Math.toRadians(lineEnd.latitude() - lineStart.latitude()) * EARTH_RADIUS_METERS;

        double px = Math.toRadians(point.longitude() - lineStart.longitude()) * cosRefLat * EARTH_RADIUS_METERS;
        double py = Math.toRadians(point.latitude() - lineStart.latitude()) * EARTH_RADIUS_METERS;

        double segmentLengthSq = (bx * bx) + (by * by);
        if (segmentLengthSq == 0.0) {
            return Math.hypot(px, py);
        }

        double projectionFactor = ((px * bx) + (py * by)) / segmentLengthSq;
        double clampedT = Math.max(0.0, Math.min(1.0, projectionFactor));

        double closestX = clampedT * bx;
        double closestY = clampedT * by;

        return Math.hypot(px - closestX, py - closestY);
    }
}
