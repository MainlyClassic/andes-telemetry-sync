package com.example.telemetry.infrastructure.adapter.in.cli;

import com.example.telemetry.domain.port.in.IngestGpxRoutePort;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort.IngestionResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.DefaultApplicationArguments;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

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
    void shouldInvokeIngestPortWithDerivedRouteId(@TempDir Path tempDir) {
        Path sampleFile = tempDir.resolve("alpine-loop.gpx");
        AtomicReference<Path> capturedPath = new AtomicReference<>();
        AtomicReference<String> capturedId = new AtomicReference<>();

        IngestGpxRoutePort stubPort = (path, id) -> {
            capturedPath.set(path);
            capturedId.set(id);
            return new IngestionResult(id, "Alpine Loop", 10, 9, 1, 1250.5, 180.0);
        };

        TelemetryCliRunner runner = new TelemetryCliRunner(stubPort);
        runner.run(new DefaultApplicationArguments("--ingest=" + sampleFile));

        assertThat(capturedPath.get()).isEqualTo(sampleFile.toAbsolutePath().normalize());
        assertThat(capturedId.get()).isEqualTo("alpine-loop");
    }
}
