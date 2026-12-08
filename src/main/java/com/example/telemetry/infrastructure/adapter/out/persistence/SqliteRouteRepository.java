package com.example.telemetry.infrastructure.adapter.out.persistence;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;
import com.example.telemetry.domain.port.out.RouteRepository;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class SqliteRouteRepository implements RouteRepository {

    private static final int BUSY_TIMEOUT_MS = 5000;

    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;

    public SqliteRouteRepository(DataSource dataSource) {
        Objects.requireNonNull(dataSource, "DataSource must not be null");
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.transactionTemplate = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        initializeSchema();
    }

    public static DataSource createFileDataSource(Path dbPath) {
        Objects.requireNonNull(dbPath, "Database path must not be null");
        Path normalized = dbPath.toAbsolutePath().normalize();
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("org.sqlite.JDBC");
        ds.setUrl("jdbc:sqlite:" + normalized);
        return ds;
    }

    private void initializeSchema() {
        jdbcTemplate.execute("PRAGMA journal_mode = WAL");
        jdbcTemplate.execute("PRAGMA busy_timeout = " + BUSY_TIMEOUT_MS);
        jdbcTemplate.execute("PRAGMA foreign_keys = ON");
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS routes (
                    id TEXT PRIMARY KEY,
                    name TEXT NOT NULL
                )
                """);
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS track_points (
                    route_id TEXT NOT NULL,
                    seq INTEGER NOT NULL,
                    latitude REAL NOT NULL,
                    longitude REAL NOT NULL,
                    elevation_meters REAL NOT NULL,
                    timestamp_utc TEXT NOT NULL,
                    PRIMARY KEY (route_id, seq),
                    FOREIGN KEY (route_id) REFERENCES routes(id) ON DELETE CASCADE
                )
                """);
    }

    @Override
    public void save(GpxRoute route) {
        Objects.requireNonNull(route, "Route must not be null");

        jdbcTemplate.execute("PRAGMA busy_timeout = " + BUSY_TIMEOUT_MS);
        jdbcTemplate.execute("PRAGMA foreign_keys = ON");

        transactionTemplate.executeWithoutResult(status -> {
            jdbcTemplate.update(
                    "INSERT INTO routes (id, name) VALUES (?, ?) ON CONFLICT(id) DO UPDATE SET name = excluded.name",
                    route.id(), route.name()
            );
            jdbcTemplate.update("DELETE FROM track_points WHERE route_id = ?", route.id());

            List<TrackPoint> points = route.points();
            if (!points.isEmpty()) {
                jdbcTemplate.batchUpdate(
                        """
                        INSERT INTO track_points (route_id, seq, latitude, longitude, elevation_meters, timestamp_utc)
                        VALUES (?, ?, ?, ?, ?, ?)
                        """,
                        new BatchPreparedStatementSetter() {
                            @Override
                            public void setValues(PreparedStatement ps, int i) throws SQLException {
                                TrackPoint p = points.get(i);
                                ps.setString(1, route.id());
                                ps.setInt(2, i);
                                ps.setDouble(3, p.latitude());
                                ps.setDouble(4, p.longitude());
                                ps.setDouble(5, p.elevationMeters());
                                ps.setString(6, p.timestamp().toString());
                            }

                            @Override
                            public int getBatchSize() {
                                return points.size();
                            }
                        }
                );
            }
        });
    }

    @Override
    public Optional<GpxRoute> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        List<String> names = jdbcTemplate.query(
                "SELECT name FROM routes WHERE id = ?",
                (rs, rowNum) -> rs.getString("name"),
                id
        );
        if (names.isEmpty()) {
            return Optional.empty();
        }

        List<TrackPoint> points = jdbcTemplate.query(
                """
                SELECT latitude, longitude, elevation_meters, timestamp_utc
                FROM track_points
                WHERE route_id = ?
                ORDER BY seq ASC
                """,
                (rs, rowNum) -> new TrackPoint(
                        rs.getDouble("latitude"),
                        rs.getDouble("longitude"),
                        rs.getDouble("elevation_meters"),
                        Instant.parse(rs.getString("timestamp_utc"))
                ),
                id
        );

        return Optional.of(new GpxRoute(id, names.get(0), points));
    }

    @Override
    public List<String> findAllIds() {
        return jdbcTemplate.query(
                "SELECT id FROM routes ORDER BY id ASC",
                (rs, rowNum) -> rs.getString("id")
        );
    }

    @Override
    public boolean deleteById(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        jdbcTemplate.execute("PRAGMA busy_timeout = " + BUSY_TIMEOUT_MS);
        jdbcTemplate.execute("PRAGMA foreign_keys = ON");

        Integer affected = transactionTemplate.execute(status ->
                jdbcTemplate.update("DELETE FROM routes WHERE id = ?", id)
        );
        return affected != null && affected > 0;
    }
}
