package com.example.telemetry.application.usecase;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort;
import com.example.telemetry.domain.port.out.GpxParser;
import com.example.telemetry.domain.port.out.RouteRepository;
import com.example.telemetry.domain.service.GeodesicCalculator;

import java.nio.file.Path;
import java.util.Objects;

public class IngestGpxRouteUseCase implements IngestGpxRoutePort {

    private final GpxParser gpxParser;
    private final GeodesicCalculator geodesicCalculator;
    private final RouteRepository routeRepository;

    public IngestGpxRouteUseCase(
            GpxParser gpxParser,
            GeodesicCalculator geodesicCalculator,
            RouteRepository routeRepository
    ) {
        this.gpxParser = Objects.requireNonNull(gpxParser, "GpxParser must not be null");
        this.geodesicCalculator = Objects.requireNonNull(geodesicCalculator, "GeodesicCalculator must not be null");
        this.routeRepository = Objects.requireNonNull(routeRepository, "RouteRepository must not be null");
    }

    @Override
    public IngestionResult ingest(Path gpxFile, String routeId) {
        GpxRoute rawRoute = gpxParser.parse(gpxFile, routeId);
        GpxRoute cleanedRoute = geodesicCalculator.filterAnomalies(rawRoute);

        routeRepository.save(cleanedRoute);

        int rawCount = rawRoute.points().size();
        int validCount = cleanedRoute.points().size();
        double totalDistance = geodesicCalculator.totalDistanceMeters(cleanedRoute);
        double totalElevationGain = geodesicCalculator.totalElevationGainMeters(cleanedRoute);

        return new IngestionResult(
                cleanedRoute.id(),
                cleanedRoute.name(),
                rawCount,
                validCount,
                rawCount - validCount,
                totalDistance,
                totalElevationGain
        );
    }
}
