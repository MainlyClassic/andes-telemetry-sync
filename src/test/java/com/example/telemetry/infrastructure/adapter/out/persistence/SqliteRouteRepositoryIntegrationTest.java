package com.example.telemetry.infrastructure.adapter.out.persistence;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SqliteRouteRepositoryIntegrationTest {

    @Test
    void shouldPersistReloadUpdateAndDeleteRoute(@TempDir Path tempDir) {
        Path dbFile = tempDir.resolve("telemetry-test.sqlite");
        DataSource dataSource = SqliteRouteRepository.createFileDataSource(dbFile);
        SqliteRouteRepository repository = new SqliteRouteRepository(dataSource);

        Instant t0 = Instant.parse("2026-01-01T10:00:00Z");
        GpxRoute original = new GpxRoute(
                "route-01",
                "High Altitude Loop",
                List.of(
                        new TrackPoint(-32.8900, -68.8400, 2100.0, t0),
                        new TrackPoint(-32.8905, -68.8405, 2125.5, t0.plusSeconds(30))
                )
        );

        repository.save(original);

        Optional<GpxRoute> loaded = repository.findById("route-01");
        assertThat(loaded).isPresent();
        assertThat(loaded.get()).isEqualTo(original);
        assertThat(repository.findAllIds()).containsExactly("route-01");

        assertThat(repository.deleteById("route-01")).isTrue();
        assertThat(repository.findById("route-01")).isEmpty();
    }
}
