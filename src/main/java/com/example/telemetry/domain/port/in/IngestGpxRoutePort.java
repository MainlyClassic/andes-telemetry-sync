package com.example.telemetry.domain.port.in;

import java.nio.file.Path;

public interface IngestGpxRoutePort {
    IngestionResult ingest(Path gpxFile, String routeId);

    record IngestionResult(
            String routeId,
            String routeName,
            int rawPointCount,
            int validPointCount,
            int filteredPointCount,
            double totalDistanceMeters,
            double totalElevationGainMeters
    ) {}
}
