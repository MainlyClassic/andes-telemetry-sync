package com.example.telemetry.domain.model;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TrackPointTest {

    @Test
    void shouldCreateValidTrackPoint() {
        Instant now = Instant.parse("2026-01-01T10:00:00Z");
        TrackPoint point = new TrackPoint(-32.8895, -68.8458, 750.0, now);

        assertThat(point.latitude()).isEqualTo(-32.8895);
        assertThat(point.longitude()).isEqualTo(-68.8458);
        assertThat(point.elevationMeters()).isEqualTo(750.0);
        assertThat(point.timestamp()).isEqualTo(now);
    }

    @Test
    void shouldRejectOutOfRangeLatitude() {
        assertThatThrownBy(() -> new TrackPoint(91.0, 0.0, 100.0, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Latitude");
    }

    @Test
    void shouldRejectOutOfRangeLongitude() {
        assertThatThrownBy(() -> new TrackPoint(0.0, -181.0, 100.0, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Longitude");
    }

    @Test
    void shouldRejectNonFiniteElevation() {
        assertThatThrownBy(() -> new TrackPoint(0.0, 0.0, Double.NaN, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Elevation");
    }
}
