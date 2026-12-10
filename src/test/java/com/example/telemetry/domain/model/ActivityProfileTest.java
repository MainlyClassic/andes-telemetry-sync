package com.example.telemetry.domain.model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ActivityProfileTest {

    @ParameterizedTest
    @CsvSource({
            "hiking, HIKING, 6.0, 1.5",
            "HIKING, HIKING, 6.0, 1.5",
            "trail_running, TRAIL_RUNNING, 12.0, 2.5",
            "trail-running, TRAIL_RUNNING, 12.0, 2.5",
            "  Trail-Running  , TRAIL_RUNNING, 12.0, 2.5",
            "CYCLING, CYCLING, 35.0, 5.0",
            "cycling, CYCLING, 35.0, 5.0"
    })
    void shouldParseProfileCaseInsensitivelyAndExposeExpectedThresholds(
            String rawInput,
            ActivityProfile expectedProfile,
            double expectedMaxSpeed,
            double expectedMaxVerticalRate
    ) {
        ActivityProfile parsed = ActivityProfile.fromString(rawInput);

        assertThat(parsed).isEqualTo(expectedProfile);
        assertThat(parsed.maxSpeedMps()).isEqualTo(expectedMaxSpeed);
        assertThat(parsed.maxVerticalRateMps()).isEqualTo(expectedMaxVerticalRate);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "swimming", "mountaineering_extreme", "123"})
    void shouldRejectNullBlankOrUnknownProfiles(String invalidProfile) {
        assertThatThrownBy(() -> ActivityProfile.fromString(invalidProfile))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
