package com.example.telemetry.infrastructure.config;

import com.example.telemetry.application.usecase.IngestGpxRouteUseCase;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort;
import com.example.telemetry.domain.port.out.GpxParser;
import com.example.telemetry.domain.port.out.RouteExporter;
import com.example.telemetry.domain.port.out.RouteRepository;
import com.example.telemetry.domain.service.GeodesicCalculator;
import com.example.telemetry.infrastructure.adapter.out.geojson.GeoJsonRouteExporter;
import com.example.telemetry.infrastructure.adapter.out.gpx.DeterministicGpxParser;
import com.example.telemetry.infrastructure.adapter.out.persistence.SqliteRouteRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
public class TelemetryConfig {

    @Bean
    public DataSource telemetryDataSource(
            @Value("${telemetry.storage.sqlite-path:./data/telemetry.sqlite}") String sqlitePath
    ) {
        Path dbPath = Path.of(sqlitePath).toAbsolutePath().normalize();
        Path parent = dbPath.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to create SQLite storage directory: " + parent, e);
            }
        }
        return SqliteRouteRepository.createFileDataSource(dbPath);
    }

    @Bean
    public GpxParser gpxParser() {
        return new DeterministicGpxParser();
    }

    @Bean
    public GeodesicCalculator geodesicCalculator() {
        return new GeodesicCalculator();
    }

    @Bean
    public RouteRepository routeRepository(DataSource telemetryDataSource) {
        return new SqliteRouteRepository(telemetryDataSource);
    }

    @Bean
    public RouteExporter routeExporter() {
        return new GeoJsonRouteExporter();
    }

    @Bean
    public IngestGpxRoutePort ingestGpxRouteUseCase(
            GpxParser gpxParser,
            GeodesicCalculator geodesicCalculator,
            RouteRepository routeRepository
    ) {
        return new IngestGpxRouteUseCase(gpxParser, geodesicCalculator, routeRepository);
    }
}
