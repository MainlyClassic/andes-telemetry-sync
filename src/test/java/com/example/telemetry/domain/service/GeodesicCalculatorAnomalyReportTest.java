package com.example.telemetry.domain.service;

import com.example.telemetry.domain.model.ActivityProfile;
import com.example.telemetry.domain.model.AnomalyReason;
import com.example.telemetry.domain.model.FilterReport;
import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.PointAnomaly;
import com.example.telemetry.domain.model.TrackPoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeodesicCalculatorAnomalyReportTest {

    private final GeodesicCalculator calculator = new GeodesicCalculator();

    @ParameterizedTest
    @CsvSource({
            "HIKING, 1, 1",
            "TRAIL_RUNNING, 2, 0",
            "CYCLING, 2, 0"
    })
    void shouldApplyProfileSpecificSpeedThresholdToTenMetersPerSecondStep(
            ActivityProfile profile,
            int expectedValidPoints,
            int expectedAnomalies
    ) {
        Instant t0 = Instant.parse("2026-03-10T09:00:00Z");
        TrackPoint p0 = new TrackPoint(-32.890000, -68.840000, 1000.0, t0);
        // Desplazamiento de ~100 m en 10 s (~10.0 m/s): supera HIKING (6.0), pasa TRAIL_RUNNING (12.0) y CYCLING (35.0)
        TrackPoint p1 = new TrackPoint(-32.890900, -68.840000, 1002.0, t0.plusSeconds(10));

        GpxRoute route = new GpxRoute("profile-check", "Profile Threshold Check", List.of(p0, p1));

        FilterReport report = calculator.filterWithReport(route, profile);

        assertThat(report.cleanedRoute().points()).hasSize(expectedValidPoints);
        assertThat(report.anomalies()).hasSize(expectedAnomalies);
        if (expectedAnomalies > 0) {
            PointAnomaly anomaly = report.anomalies().get(0);
            assertThat(anomaly.originalIndex()).isEqualTo(1);
            assertThat(anomaly.point()).isEqualTo(p1);
            assertThat(anomaly.reason()).isEqualTo(AnomalyReason.SPEED_SPIKE);
            assertThat(anomaly.thresholdValue()).isEqualTo(profile.maxSpeedMps());
            assertThat(anomaly.measuredValue()).isGreaterThan(profile.maxSpeedMps());
        }
    }

    @Test
    void shouldReportAllThreeAnomalyReasonsWithDeterministicPriorityAndOriginalIndices() {
        Instant t0 = Instant.parse("2026-03-10T09:00:00Z");

        TrackPoint p0 = new TrackPoint(-32.890000, -68.840000, 1000.0, t0);
        // Índice 1: timestamp regresivo (prioridad 1, incluso si la distancia/elevación también saltan)
        TrackPoint p1NonMonotonic = new TrackPoint(-32.950000, -68.900000, 2500.0, t0.minusSeconds(5));
        // Índice 2: punto válido normal (~11 m en 10 s = 1.1 m/s, +2 m en 10 s = 0.2 m/s)
        TrackPoint p2Valid = new TrackPoint(-32.890100, -68.840000, 1002.0, t0.plusSeconds(10));
        // Índice 3: salto horizontal brusco (~1.11 km en 10 s = ~111 m/s > 6.0 m/s)
        TrackPoint p3SpeedSpike = new TrackPoint(-32.900100, -68.840000, 1005.0, t0.plusSeconds(20));
        // Índice 4: salto vertical brusco respecto a p2Valid (+50 m en 10 s = 5.0 m/s > 1.5 m/s, avance horizontal ~11 m)
        TrackPoint p4ElevationSpike = new TrackPoint(-32.890200, -68.840000, 1052.0, t0.plusSeconds(20));
        // Índice 5: punto válido final respecto a p2Valid (~22 m en 20 s = 1.1 m/s, +4 m en 20 s = 0.2 m/s)
        TrackPoint p5Valid = new TrackPoint(-32.890300, -68.840000, 1006.0, t0.plusSeconds(30));

        GpxRoute route = new GpxRoute(
                "mixed-anomalies",
                "Mixed Anomalies Track",
                List.of(p0, p1NonMonotonic, p2Valid, p3SpeedSpike, p4ElevationSpike, p5Valid)
        );

        FilterReport report = calculator.filterWithReport(route, ActivityProfile.HIKING);

        assertThat(report.cleanedRoute().points()).containsExactly(p0, p2Valid, p5Valid);
        assertThat(report.hasAnomalies()).isTrue();
        assertThat(report.anomalies()).hasSize(3);

        PointAnomaly first = report.anomalies().get(0);
        assertThat(first.originalIndex()).isEqualTo(1);
        assertThat(first.reason()).isEqualTo(AnomalyReason.NON_MONOTONIC_TIMESTAMP);
        assertThat(first.measuredValue()).isLessThanOrEqualTo(0.0);
        assertThat(first.thresholdValue()).isEqualTo(0.0);

        PointAnomaly second = report.anomalies().get(1);
        assertThat(second.originalIndex()).isEqualTo(3);
        assertThat(second.reason()).isEqualTo(AnomalyReason.SPEED_SPIKE);
        assertThat(second.thresholdValue()).isEqualTo(6.0);

        PointAnomaly third = report.anomalies().get(2);
        assertThat(third.originalIndex()).isEqualTo(4);
        assertThat(third.reason()).isEqualTo(AnomalyReason.ELEVATION_SPIKE);
        assertThat(third.measuredValue()).isEqualTo(5.0);
        assertThat(third.thresholdValue()).isEqualTo(1.5);
    }

    @Test
    void shouldRejectNullRouteOrNullProfile() {
        GpxRoute route = new GpxRoute("id-1", "Valid", List.of());

        assertThatThrownBy(() -> calculator.filterWithReport(null, ActivityProfile.HIKING))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> calculator.filterWithReport(route, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> calculator.filterAnomalies(route, null))
                .isInstanceOf(NullPointerException.class);
    }
}
