package com.example.telemetry.infrastructure.adapter.out.geojson;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeoJsonRouteExporterTest {

    private final GeoJsonRouteExporter exporter = new GeoJsonRouteExporter();

    @Test
    void shouldExportValidRfc7946GeoJsonFeatureWithLongitudeFirstOrder(@TempDir Path tempDir) throws Exception {
        Instant t0 = Instant.parse("2026-02-01T08:00:00Z");
        GpxRoute route = new GpxRoute(
                "route-geo-01",
                "North \"Ridge\" Trail",
                List.of(
                        new TrackPoint(-32.8905, -68.8412, 1450.5, t0),
                        new TrackPoint(-32.8915, -68.8425, 1480.0, t0.plusSeconds(45))
                )
        );

        Path outputFile = tempDir.resolve("nested/dir/route.geojson");

        Locale previousLocale = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            exporter.export(route, outputFile);
        } finally {
            Locale.setDefault(previousLocale);
        }

        assertThat(outputFile).isRegularFile();
        String json = Files.readString(outputFile, StandardCharsets.UTF_8);

        assertThat(json)
                .contains("\"type\": \"Feature\"")
                .contains("\"id\": \"route-geo-01\"")
                .contains("\"name\": \"North \\\"Ridge\\\" Trail\"")
                .contains("\"pointCount\": 2")
                .contains("\"type\": \"LineString\"")
                .contains("[-68.8412, -32.8905, 1450.5]")
                .contains("[-68.8425, -32.8915, 1480.0]");
    }

    @Test
    void shouldRejectNullRouteOrOutputPath(@TempDir Path tempDir) {
        GpxRoute route = new GpxRoute("id-1", "Name", List.of());
        Path file = tempDir.resolve("out.geojson");

        assertThatThrownBy(() -> exporter.export(null, file))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> exporter.export(route, null))
                .isInstanceOf(NullPointerException.class);
    }
}
