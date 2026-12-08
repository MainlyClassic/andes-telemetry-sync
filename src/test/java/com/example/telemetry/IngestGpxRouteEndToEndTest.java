package com.example.telemetry;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort.IngestionResult;
import com.example.telemetry.domain.port.out.RouteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

@SpringBootTest
class IngestGpxRouteEndToEndTest {

    @TempDir
    static Path tempDir;

    @DynamicPropertySource
    static void registerSqliteProperties(DynamicPropertyRegistry registry) {
        Path dbFile = tempDir.resolve("e2e-telemetry.sqlite");
        registry.add("telemetry.storage.sqlite-path", () -> dbFile.toAbsolutePath().normalize().toString());
    }

    @Autowired
    private IngestGpxRoutePort ingestGpxRouteUseCase;

    @Autowired
    private RouteRepository routeRepository;

    @Test
    void shouldParseFilterAnomaliesAndPersistRouteEndToEnd() throws Exception {
        String gpxXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="andes-telemetry-sync" xmlns="http://www.topografix.com/GPX/1/1">
                  <trk>
                    <name>Ridge Traverse E2E</name>
                    <trkseg>
                      <trkpt lat="-32.8900" lon="-68.8400">
                        <ele>1500.0</ele>
                        <time>2026-01-01T10:00:00Z</time>
                      </trkpt>
                      <trkpt lat="-32.8901" lon="-68.8400">
                        <ele>1504.0</ele>
                        <time>2026-01-01T10:00:10Z</time>
                      </trkpt>
                      <trkpt lat="-32.9900" lon="-68.8400">
                        <ele>1506.0</ele>
                        <time>2026-01-01T10:00:20Z</time>
                      </trkpt>
                      <trkpt lat="-32.8902" lon="-68.8400">
                        <ele>2100.0</ele>
                        <time>2026-01-01T10:00:30Z</time>
                      </trkpt>
                      <trkpt lat="-32.8903" lon="-68.8400">
                        <ele>1510.0</ele>
                        <time>2026-01-01T10:00:40Z</time>
                      </trkpt>
                    </trkseg>
                  </trk>
                </gpx>
                """;

        Path gpxFile = tempDir.resolve("ridge-traverse.gpx");
        Files.writeString(gpxFile, gpxXml, StandardCharsets.UTF_8);

        IngestionResult result = ingestGpxRouteUseCase.ingest(gpxFile, "e2e-route-01");

        assertThat(result.routeId()).isEqualTo("e2e-route-01");
        assertThat(result.routeName()).isEqualTo("Ridge Traverse E2E");
        assertThat(result.rawPointCount()).isEqualTo(5);
        assertThat(result.validPointCount()).isEqualTo(3);
        assertThat(result.filteredPointCount()).isEqualTo(2);
        assertThat(result.totalElevationGainMeters()).isCloseTo(10.0, within(0.001));
        assertThat(result.totalDistanceMeters()).isGreaterThan(30.0);

        Optional<GpxRoute> persisted = routeRepository.findById("e2e-route-01");
        assertThat(persisted).isPresent();
        assertThat(persisted.get().points()).hasSize(3);
    }
}
