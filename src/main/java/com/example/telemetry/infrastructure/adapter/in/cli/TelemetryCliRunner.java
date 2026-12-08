package com.example.telemetry.infrastructure.adapter.in.cli;

import com.example.telemetry.domain.port.in.IngestGpxRoutePort;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort.IngestionResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    public TelemetryCliRunner(IngestGpxRoutePort ingestGpxRoutePort) {
        this.ingestGpxRoutePort = Objects.requireNonNull(ingestGpxRoutePort, "IngestGpxRoutePort must not be null");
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

        IngestionResult result = ingestGpxRoutePort.ingest(gpxPath, routeId);

        log.info(
                "Ingested route [id={}, name='{}', raw={}, valid={}, filtered={}, distance={}m, elevationGain={}m]",
                result.routeId(),
                result.routeName(),
                result.rawPointCount(),
                result.validPointCount(),
                result.filteredPointCount(),
                String.format(Locale.US, "%.2f", result.totalDistanceMeters()),
                String.format(Locale.US, "%.2f", result.totalElevationGainMeters())
        );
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
