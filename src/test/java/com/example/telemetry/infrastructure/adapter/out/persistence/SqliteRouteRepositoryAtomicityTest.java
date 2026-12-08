package com.example.telemetry.infrastructure.adapter.out.persistence;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SqliteRouteRepositoryAtomicityTest {

    @Test
    void shouldRollbackCompletelyWhenMidBatchFailureOccursDuringUpdate(@TempDir Path tempDir) {
        Path dbFile = tempDir.resolve("atomicity-test.sqlite");
        DataSource dataSource = SqliteRouteRepository.createFileDataSource(dbFile);
        SqliteRouteRepository repository = new SqliteRouteRepository(dataSource);
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);

        Instant t0 = Instant.parse("2026-01-15T10:00:00Z");
        GpxRoute originalRoute = new GpxRoute(
                "route-atomic-01",
                "Original Intact Route",
                List.of(
                        new TrackPoint(-32.8900, -68.8400, 1000.0, t0),
                        new TrackPoint(-32.8905, -68.8405, 1020.0, t0.plusSeconds(30))
                )
        );

        repository.save(originalRoute);

        jdbc.execute("""
                CREATE TRIGGER fail_on_second_point
                BEFORE INSERT ON track_points
                WHEN NEW.seq = 1
                BEGIN
                    SELECT RAISE(ABORT, 'Simulated mid-batch failure');
                END;
                """);

        GpxRoute updatedRoute = new GpxRoute(
                "route-atomic-01",
                "Corrupted Updated Route",
                List.of(
                        new TrackPoint(-32.9000, -68.8500, 1500.0, t0.plusSeconds(60)),
                        new TrackPoint(-32.9010, -68.8510, 1550.0, t0.plusSeconds(90))
                )
        );

        assertThatThrownBy(() -> repository.save(updatedRoute))
                .isInstanceOf(DataAccessException.class);

        Optional<GpxRoute> reloaded = repository.findById("route-atomic-01");
        assertThat(reloaded).isPresent();
        assertThat(reloaded.get()).isEqualTo(originalRoute);
    }
}
