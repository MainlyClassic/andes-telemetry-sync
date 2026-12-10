package com.example.telemetry.application.usecase;

import com.example.telemetry.domain.model.ActivityProfile;
import com.example.telemetry.domain.model.AnomalyReason;
import com.example.telemetry.domain.model.FilterReport;
import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.PointAnomaly;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort;
import com.example.telemetry.domain.port.out.GpxParser;
import com.example.telemetry.domain.port.out.RouteRepository;
import com.example.telemetry.domain.service.GeodesicCalculator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

public class IngestGpxRouteUseCase implements IngestGpxRoutePort {

    private static final Logger log = LoggerFactory.getLogger(IngestGpxRouteUseCase.class);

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
    public IngestionResult ingest(Path gpxPath, String routeId) {
        return ingest(gpxPath, routeId, ActivityProfile.CYCLING);
    }

    @Override
    public IngestionResult ingest(Path gpxPath, String routeId, ActivityProfile profile) {
        Objects.requireNonNull(gpxPath, "GPX path must not be null");
        Objects.requireNonNull(profile, "ActivityProfile must not be null");
        if (routeId == null || routeId.isBlank()) {
            throw new IllegalArgumentException("Route ID must not be null or blank");
        }

        GpxRoute rawRoute = gpxParser.parse(gpxPath, routeId);
        FilterReport report = geodesicCalculator.filterWithReport(rawRoute, profile);
        GpxRoute cleanedRoute = report.cleanedRoute();

        if (report.hasAnomalies()) {
            log.info(
                    "Filtered {} anomalies for route [id={}, profile={}, breakdown={}]",
                    report.anomalies().size(),
                    cleanedRoute.id(),
                    profile,
                    summarizeAnomalies(report)
            );
        }

        routeRepository.save(cleanedRoute);

        int rawCount = rawRoute.points().size();
        int validCount = cleanedRoute.points().size();
        int filteredCount = report.anomalies().size();
        double totalDistance = geodesicCalculator.totalDistanceMeters(cleanedRoute);
        double totalElevationGain = geodesicCalculator.totalElevationGainMeters(cleanedRoute);

        return new IngestionResult(
                cleanedRoute.id(),
                cleanedRoute.name(),
                rawCount,
                validCount,
                filteredCount,
                totalDistance,
                totalElevationGain
        );
    }

    private Map<AnomalyReason, Integer> summarizeAnomalies(FilterReport report) {
        Map<AnomalyReason, Integer> breakdown = new EnumMap<>(AnomalyReason.class);
        for (PointAnomaly anomaly : report.anomalies()) {
            breakdown.merge(anomaly.reason(), 1, Integer::sum);
        }
        return breakdown;
    }
}
