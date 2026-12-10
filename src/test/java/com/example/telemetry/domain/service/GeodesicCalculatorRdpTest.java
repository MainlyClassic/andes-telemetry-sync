package com.example.telemetry.domain.service;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeodesicCalculatorRdpTest {

    private final GeodesicCalculator calculator = new GeodesicCalculator();

    @Test
    void shouldRemoveCollinearIntermediatePointsAndPreserveEndpoints() {
        Instant t0 = Instant.parse("2026-02-01T08:00:00Z");
        TrackPoint start = new TrackPoint(-32.8900, -68.8400, 1000.0, t0);
        TrackPoint mid1 = new TrackPoint(-32.8910, -68.8400, 1010.0, t0.plusSeconds(10));
        TrackPoint mid2 = new TrackPoint(-32.8920, -68.8400, 1020.0, t0.plusSeconds(20));
        TrackPoint end = new TrackPoint(-32.8930, -68.8400, 1030.0, t0.plusSeconds(30));

        GpxRoute route = new GpxRoute("rdp-straight", "Straight Meridian Segment", List.of(start, mid1, mid2, end));

        GpxRoute simplified = calculator.simplify(route, 5.0);

        assertThat(simplified.id()).isEqualTo("rdp-straight");
        assertThat(simplified.name()).isEqualTo("Straight Meridian Segment");
        assertThat(simplified.points()).containsExactly(start, end);
    }

    @Test
    void shouldPreserveSignificantSwitchbackVertexAboveEpsilon() {
        Instant t0 = Instant.parse("2026-02-01T08:00:00Z");
        TrackPoint p0 = new TrackPoint(-32.8900, -68.8400, 1000.0, t0);
        TrackPoint switchbackPeak = new TrackPoint(-32.8910, -68.8390, 1050.0, t0.plusSeconds(30));
        TrackPoint p2 = new TrackPoint(-32.8920, -68.8400, 1100.0, t0.plusSeconds(60));

        GpxRoute route = new GpxRoute("rdp-switchback", "Switchback Ridge", List.of(p0, switchbackPeak, p2));

        GpxRoute simplified = calculator.simplify(route, 15.0);

        assertThat(simplified.points()).containsExactly(p0, switchbackPeak, p2);
    }

    @Test
    void shouldReturnUnchangedRouteWhenFewerThanThreePoints() {
        Instant t0 = Instant.parse("2026-02-01T08:00:00Z");
        GpxRoute empty = new GpxRoute("rdp-empty", "Empty", List.of());
        GpxRoute twoPoints = new GpxRoute("rdp-two", "Two Points", List.of(
                new TrackPoint(-32.8900, -68.8400, 1000.0, t0),
                new TrackPoint(-32.8910, -68.8410, 1010.0, t0.plusSeconds(10))
        ));

        assertThat(calculator.simplify(empty, 10.0).points()).isEmpty();
        assertThat(calculator.simplify(twoPoints, 10.0).points()).hasSize(2);
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.0, -5.0, Double.NaN, Double.POSITIVE_INFINITY})
    void shouldRejectNonPositiveOrNonFiniteEpsilon(double invalidEpsilon) {
        GpxRoute route = new GpxRoute("rdp-invalid", "Valid Route", List.of());

        assertThatThrownBy(() -> calculator.simplify(route, invalidEpsilon))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("epsilon");
    }

    @Test
    void shouldHandleLargeDenseTrackIterativelyWithoutStackOverflow() {
        Instant t0 = Instant.parse("2026-02-01T08:00:00Z");
        int count = 25_000;
        List<TrackPoint> densePoints = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            double lat = -32.8900 + (i * 0.00001);
            densePoints.add(new TrackPoint(lat, -68.8400, 1000.0 + (i * 0.01), t0.plusSeconds(i)));
        }
        GpxRoute denseRoute = new GpxRoute("rdp-dense", "Dense Telemetry", densePoints);

        GpxRoute simplified = calculator.simplify(denseRoute, 2.0);

        assertThat(simplified.points()).hasSize(2);
        assertThat(simplified.points().get(0)).isEqualTo(densePoints.get(0));
        assertThat(simplified.points().get(1)).isEqualTo(densePoints.get(count - 1));
    }
}
