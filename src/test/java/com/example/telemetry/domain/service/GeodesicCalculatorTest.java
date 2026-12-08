package com.example.telemetry.domain.service;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GeodesicCalculatorTest {

    private final GeodesicCalculator calculator = new GeodesicCalculator();

    @Test
    void shouldComputeHaversineDistanceAccurately() {
        Instant t0 = Instant.parse("2026-01-01T10:00:00Z");
        // 1 grado de latitud en el ecuador ~ 111,195 m
        TrackPoint p1 = new TrackPoint(0.0, 0.0, 0.0, t0);
        TrackPoint p2 = new TrackPoint(1.0, 0.0, 0.0, t0.plusSeconds(3600));

        double distance = calculator.haversineDistanceMeters(p1, p2);

        assertThat(distance).isCloseTo(111_195.0, within(50.0));
    }

    @Test
    void shouldFilterGpsSpeedSpikeAndElevationAnomaly() {
        Instant t0 = Instant.parse("2026-01-01T10:00:00Z");

        TrackPoint p0 = new TrackPoint(-32.8900, -68.8400, 1000.0, t0);
        TrackPoint p1Valid = new TrackPoint(-32.8901, -68.8400, 1002.0, t0.plusSeconds(10));
        // Salto GPS anómalo (~11 km en 10 segundos -> ~1100 m/s)
        TrackPoint p2SpeedSpike = new TrackPoint(-32.9900, -68.8400, 1005.0, t0.plusSeconds(20));
        // Anomalía vertical (+500 m en 10 segundos -> 50 m/s)
        TrackPoint p3ElevationSpike = new TrackPoint(-32.8902, -68.8400, 1502.0, t0.plusSeconds(30));
        // Timestamp duplicado respecto a p1Valid (regresivo/igual)
        TrackPoint p4DuplicateTime = new TrackPoint(-32.8902, -68.8400, 1003.0, t0.plusSeconds(10));
        TrackPoint p5Valid = new TrackPoint(-32.8903, -68.8400, 1006.0, t0.plusSeconds(40));

        GpxRoute rawRoute = new GpxRoute(
                "route-01",
                "Test Mountain Track",
                List.of(p0, p1Valid, p2SpeedSpike, p3ElevationSpike, p4DuplicateTime, p5Valid)
        );

        GpxRoute cleaned = calculator.filterAnomalies(rawRoute);

        assertThat(cleaned.points()).containsExactly(p0, p1Valid, p5Valid);
        assertThat(calculator.totalElevationGainMeters(cleaned)).isCloseTo(6.0, within(0.001));
    }
}
