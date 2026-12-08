package com.example.telemetry.infrastructure.adapter.out.gpx;

import com.example.telemetry.domain.model.GpxRoute;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeterministicGpxParserTest {

    private final DeterministicGpxParser parser = new DeterministicGpxParser();

    @Test
    void shouldParseValidUtf8GpxFile(@TempDir Path tempDir) throws Exception {
        String gpxXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <gpx version="1.1" creator="andes-telemetry-sync" xmlns="[http://www.topografix.com/GPX/1/1](http://www.topografix.com/GPX/1/1)">
                  <trk>
                    <name>Ruta Cordón Montañoso</name>
                    <trkseg>
                      <trkpt lat="-32.8900" lon="-68.8400">
                        <ele>1000.5</ele>
                        <time>2026-01-01T10:00:00Z</time>
                      </trkpt>
                      <trkpt lat="-32.8910" lon="-68.8410">
                        <ele>1015.0</ele>
                        <time>2026-01-01T10:01:00Z</time>
                      </trkpt>
                    </trkseg>
                  </trk>
                </gpx>
                """;

        Path gpxFile = tempDir.resolve("sample.gpx");
        Files.writeString(gpxFile, gpxXml, StandardCharsets.UTF_8);

        GpxRoute route = parser.parse(gpxFile, "route-gpx-1");

        assertThat(route.id()).isEqualTo("route-gpx-1");
        assertThat(route.name()).isEqualTo("Ruta Cordón Montañoso");
        assertThat(route.points()).hasSize(2);
        assertThat(route.points().get(0).elevationMeters()).isEqualTo(1000.5);
        assertThat(route.points().get(1).timestamp()).isEqualTo(Instant.parse("2026-01-01T10:01:00Z"));
    }

    @Test
    void shouldRejectXxePayload(@TempDir Path tempDir) throws Exception {
        String maliciousXml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
                <gpx version="1.1"><trk><name>&xxe;</name></trk></gpx>
                """;

        Path gpxFile = tempDir.resolve("xxe.gpx");
        Files.writeString(gpxFile, maliciousXml, StandardCharsets.UTF_8);

        assertThatThrownBy(() -> parser.parse(gpxFile, "route-xxe"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Failed to parse GPX file");
    }
}
