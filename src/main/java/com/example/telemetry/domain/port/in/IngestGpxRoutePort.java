package com.example.telemetry.domain.port.in;

import com.example.telemetry.domain.model.ActivityProfile;

import java.nio.file.Path;
import java.util.Objects;

@FunctionalInterface
public interface IngestGpxRoutePort {

    IngestionResult ingest(Path gpxPath, String routeId);

    default IngestionResult ingest(Path gpxPath, String routeId, ActivityProfile profile) {
        Objects.requireNonNull(profile, "ActivityProfile must not be null");
        return ingest(gpxPath, routeId);
    }

    record IngestionResult(
            String routeId,
            String routeName,
            int rawPointCount,
            int validPointCount,
            int filteredPointCount,
            double totalDistanceMeters,
            double totalElevationGainMeters
    ) {
    }
}
