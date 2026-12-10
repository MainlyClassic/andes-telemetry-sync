package com.example.telemetry.domain.service;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

public final class GeodesicCalculator {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    // Umbrales por defecto para actividad outdoor / ciclismo de montaña
    public static final double DEFAULT_MAX_SPEED_MPS = 35.0;          // 126 km/h
    public static final double DEFAULT_MAX_VERTICAL_RATE_MPS = 5.0;   // 5 m/s de cambio vertical sostenido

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
     * Filtra anomalías de velocidad horizontal, tasa vertical y timestamps no crecientes
     * comparando cada punto candidato contra el último punto válido aceptado.
     */
    public GpxRoute filterAnomalies(GpxRoute route, double maxSpeedMps, double maxVerticalRateMps) {
        Objects.requireNonNull(route, "Route must not be null");
        if (!Double.isFinite(maxSpeedMps) || maxSpeedMps <= 0.0) {
            throw new IllegalArgumentException("maxSpeedMps must be positive and finite");
        }
        if (!Double.isFinite(maxVerticalRateMps) || maxVerticalRateMps <= 0.0) {
            throw new IllegalArgumentException("maxVerticalRateMps must be positive and finite");
        }

        List<TrackPoint> pts = route.points();
        if (pts.size() < 2) {
            return route;
        }

        List<TrackPoint> validPoints = new ArrayList<>(pts.size());
        TrackPoint lastValid = pts.get(0);
        validPoints.add(lastValid);

        for (int i = 1; i < pts.size(); i++) {
            TrackPoint candidate = pts.get(i);
            long elapsedMillis = Duration.between(lastValid.timestamp(), candidate.timestamp()).toMillis();

            // Descarta timestamps duplicados o regresivos para evitar división por cero o desorden temporal
            if (elapsedMillis <= 0) {
                continue;
            }

            double elapsedSeconds = elapsedMillis / 1000.0;
            double horizontalDistance = haversineDistanceMeters(lastValid, candidate);
            double horizontalSpeed = horizontalDistance / elapsedSeconds;
            double verticalRate = Math.abs(candidate.elevationMeters() - lastValid.elevationMeters()) / elapsedSeconds;

            if (horizontalSpeed <= maxSpeedMps && verticalRate <= maxVerticalRateMps) {
                validPoints.add(candidate);
                lastValid = candidate;
            }
        }

        return new GpxRoute(route.id(), route.name(), validPoints);
    }

    public GpxRoute filterAnomalies(GpxRoute route) {
        return filterAnomalies(route, DEFAULT_MAX_SPEED_MPS, DEFAULT_MAX_VERTICAL_RATE_MPS);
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
