package com.example.telemetry.infrastructure.adapter.in.cli;

import com.example.telemetry.domain.model.ActivityProfile;
import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort.IngestionResult;
import com.example.telemetry.domain.port.out.RouteExporter;
import com.example.telemetry.domain.port.out.RouteRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Component
public class TelemetryCliRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(TelemetryCliRunner.class);

    private final IngestGpxRoutePort ingestGpxRoutePort;
    private final RouteRepository routeRepository;
    private final RouteExporter routeExporter;

    public TelemetryCliRunner(IngestGpxRoutePort ingestGpxRoutePort) {
        this(ingestGpxRoutePort, null, null);
    }

    @Autowired
    public TelemetryCliRunner(
            IngestGpxRoutePort ingestGpxRoutePort,
            RouteRepository routeRepository,
            RouteExporter routeExporter
    ) {
        this.ingestGpxRoutePort = Objects.requireNonNull(ingestGpxRoutePort, "IngestGpxRoutePort must not be null");
        this.routeRepository = routeRepository;
        this.routeExporter = routeExporter;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!args.containsOption("ingest")) {
            return;
        }

        List<String> files = args.getOptionValues("ingest");
        if (files == null || files.isEmpty() || files.get(0).isBlank()) {
            throw new IllegalArgumentException("Option --ingest requires a valid GPX file path");
        }

        Path gpxPath = Path.of(files.get(0)).toAbsolutePath().normalize();
        String routeId = resolveRouteId(args, gpxPath);
        ActivityProfile profile = resolveActivityProfile(args);

        IngestionResult result = ingestGpxRoutePort.ingest(gpxPath, routeId, profile);

        log.info(
                "Ingested route [id={}, name='{}', profile={}, raw={}, valid={}, filtered={}, distance={}m, elevationGain={}m]",
                result.routeId(),
                result.routeName(),
                profile,
                result.rawPointCount(),
                result.validPointCount(),
                result.filteredPointCount(),
                String.format(Locale.US, "%.2f", result.totalDistanceMeters()),
                String.format(Locale.US, "%.2f", result.totalElevationGainMeters())
        );

        if (args.containsOption("export-geojson")) {
            exportRouteAsGeoJson(args, result.routeId());
        }
    }

    private ActivityProfile resolveActivityProfile(ApplicationArguments args) {
        if (!args.containsOption("profile")) {
            return ActivityProfile.CYCLING;
        }
        List<String> profiles = args.getOptionValues("profile");
        if (profiles == null || profiles.isEmpty() || profiles.get(0).isBlank()) {
            throw new IllegalArgumentException("Option --profile requires a valid value (hiking, trail_running, cycling)");
        }
        return ActivityProfile.fromString(profiles.get(0));
    }

    private void exportRouteAsGeoJson(ApplicationArguments args, String routeId) {
        List<String> exportPaths = args.getOptionValues("export-geojson");
        if (exportPaths == null || exportPaths.isEmpty() || exportPaths.get(0).isBlank()) {
            throw new IllegalArgumentException("Option --export-geojson requires a valid output file path");
        }
        if (routeRepository == null || routeExporter == null) {
            throw new IllegalStateException("GeoJSON export requires RouteRepository and RouteExporter");
        }

        GpxRoute route = routeRepository.findById(routeId)
                .orElseThrow(() -> new IllegalStateException("Persisted route not found for export: " + routeId));

        Path outputPath = Path.of(exportPaths.get(0)).toAbsolutePath().normalize();
        routeExporter.export(route, outputPath);
        log.info("Exported route [id={}] to GeoJSON [path={}]", routeId, outputPath);
    }

    private String resolveRouteId(ApplicationArguments args, Path gpxPath) {
        if (args.containsOption("route-id")) {
            List<String> ids = args.getOptionValues("route-id");
            if (ids != null && !ids.isEmpty() && !ids.get(0).isBlank()) {
                return ids.get(0).trim();
            }
        }
        String fileName = gpxPath.getFileName().toString();
        int dotIndex = fileName.lastIndexOf('.');
        return (dotIndex > 0) ? fileName.substring(0, dotIndex) : fileName;
    }
}
