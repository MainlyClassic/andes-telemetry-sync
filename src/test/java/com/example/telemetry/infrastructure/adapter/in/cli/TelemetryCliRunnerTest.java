package com.example.telemetry.infrastructure.adapter.in.cli;

import com.example.telemetry.domain.model.ActivityProfile;
import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort.IngestionResult;
import com.example.telemetry.domain.port.out.RouteExporter;
import com.example.telemetry.domain.port.out.RouteRepository;
import com.example.telemetry.infrastructure.adapter.out.geojson.GeoJsonRouteExporter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.DefaultApplicationArguments;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TelemetryCliRunnerTest {

    @Test
    void shouldDoNothingWhenIngestOptionIsAbsent() {
        AtomicReference<String> calledId = new AtomicReference<>();
        IngestGpxRoutePort stubPort = (path, id) -> {
            calledId.set(id);
            return new IngestionResult(id, "Test", 1, 1, 0, 0.0, 0.0);
        };

        TelemetryCliRunner runner = new TelemetryCliRunner(stubPort);
        runner.run(new DefaultApplicationArguments());

        assertThat(calledId.get()).isNull();
    }

    @Test
    void shouldInvokeIngestPortWithDerivedRouteIdAndDefaultCyclingProfile(@TempDir Path tempDir) {
        Path sampleFile = tempDir.resolve("alpine-loop.gpx");
        AtomicReference<Path> capturedPath = new AtomicReference<>();
        AtomicReference<String> capturedId = new AtomicReference<>();
        AtomicReference<ActivityProfile> capturedProfile = new AtomicReference<>();

        IngestGpxRoutePort stubPort = new IngestGpxRoutePort() {
            @Override
            public IngestionResult ingest(Path gpxPath, String routeId) {
                throw new AssertionError("Expected 3-arg ingest overload to be invoked");
            }

            @Override
            public IngestionResult ingest(Path gpxPath, String routeId, ActivityProfile profile) {
                capturedPath.set(gpxPath);
                capturedId.set(routeId);
                capturedProfile.set(profile);
                return new IngestionResult(routeId, "Alpine Loop", 10, 9, 1, 1250.5, 180.0);
            }
        };

        TelemetryCliRunner runner = new TelemetryCliRunner(stubPort);
        runner.run(new DefaultApplicationArguments("--ingest=" + sampleFile));

        assertThat(capturedPath.get()).isEqualTo(sampleFile.toAbsolutePath().normalize());
        assertThat(capturedId.get()).isEqualTo("alpine-loop");
        assertThat(capturedProfile.get()).isEqualTo(ActivityProfile.CYCLING);
    }

    @Test
    void shouldPassParsedActivityProfileWhenProfileOptionIsProvided(@TempDir Path tempDir) {
        Path sampleFile = tempDir.resolve("trail.gpx");
        AtomicReference<ActivityProfile> capturedProfile = new AtomicReference<>();

        IngestGpxRoutePort stubPort = new IngestGpxRoutePort() {
            @Override
            public IngestionResult ingest(Path gpxPath, String routeId) {
                throw new AssertionError("Expected 3-arg ingest overload to be invoked");
            }

            @Override
            public IngestionResult ingest(Path gpxPath, String routeId, ActivityProfile profile) {
                capturedProfile.set(profile);
                return new IngestionResult(routeId, "Trail", 5, 5, 0, 500.0, 50.0);
            }
        };

        TelemetryCliRunner runner = new TelemetryCliRunner(stubPort);
        runner.run(new DefaultApplicationArguments(
                "--ingest=" + sampleFile,
                "--profile=trail-running"
        ));

        assertThat(capturedProfile.get()).isEqualTo(ActivityProfile.TRAIL_RUNNING);
    }

    @Test
    void shouldRejectBlankOrUnknownProfileOption(@TempDir Path tempDir) {
        Path sampleFile = tempDir.resolve("trail.gpx");
        IngestGpxRoutePort stubPort = (path, id) ->
                new IngestionResult(id, "Trail", 1, 1, 0, 0.0, 0.0);

        TelemetryCliRunner runner = new TelemetryCliRunner(stubPort);

        assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments(
                "--ingest=" + sampleFile,
                "--profile="
        )))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("--profile");

        assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments(
                "--ingest=" + sampleFile,
                "--profile=paragliding"
        )))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown activity profile");
    }

    @Test
    void shouldExportPersistedRouteToGeoJsonWhenOptionIsProvided(@TempDir Path tempDir) throws Exception {
        Path sampleFile = tempDir.resolve("ridge.gpx");
        Path geoJsonOut = tempDir.resolve("exports/ridge.geojson");

        GpxRoute storedRoute = new GpxRoute(
                "ridge",
                "Ridge Export",
                List.of(new TrackPoint(-32.8900, -68.8400, 1200.0, Instant.parse("2026-02-01T10:00:00Z")))
        );

        IngestGpxRoutePort stubPort = (path, id) ->
                new IngestionResult(id, "Ridge Export", 1, 1, 0, 0.0, 0.0);

        RouteRepository stubRepo = new RouteRepository() {
            @Override public void save(GpxRoute route) {}
            @Override public Optional<GpxRoute> findById(String id) {
                return "ridge".equals(id) ? Optional.of(storedRoute) : Optional.empty();
            }
            @Override public List<String> findAllIds() { return List.of("ridge"); }
            @Override public boolean deleteById(String id) { return false; }
        };

        RouteExporter exporter = new GeoJsonRouteExporter();
        TelemetryCliRunner runner = new TelemetryCliRunner(stubPort, stubRepo, exporter);

        runner.run(new DefaultApplicationArguments(
                "--ingest=" + sampleFile,
                "--export-geojson=" + geoJsonOut
        ));

        assertThat(geoJsonOut).isRegularFile();
        String content = Files.readString(geoJsonOut, StandardCharsets.UTF_8);
        assertThat(content).contains("\"id\": \"ridge\"", "[-68.84, -32.89, 1200.0]");
    }

    @Test
    void shouldRejectBlankExportGeoJsonOption(@TempDir Path tempDir) {
        Path sampleFile = tempDir.resolve("ridge.gpx");
        IngestGpxRoutePort stubPort = (path, id) ->
                new IngestionResult(id, "Ridge", 1, 1, 0, 0.0, 0.0);

        TelemetryCliRunner runner = new TelemetryCliRunner(stubPort);

        assertThatThrownBy(() -> runner.run(new DefaultApplicationArguments(
                "--ingest=" + sampleFile,
                "--export-geojson="
        )))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("--export-geojson");
    }
}
