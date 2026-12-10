package com.example.telemetry.application.usecase;

import com.example.telemetry.domain.model.ActivityProfile;
import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;
import com.example.telemetry.domain.port.in.IngestGpxRoutePort.IngestionResult;
import com.example.telemetry.domain.port.out.GpxParser;
import com.example.telemetry.domain.port.out.RouteRepository;
import com.example.telemetry.domain.service.GeodesicCalculator;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class IngestGpxRouteUseCaseProfileTest {

    @Test
    void shouldFilterTenMetersPerSecondStepUnderHikingButRetainUnderCycling() {
        Instant t0 = Instant.parse("2026-03-10T09:00:00Z");
        TrackPoint p0 = new TrackPoint(-32.890000, -68.840000, 1000.0, t0);
        // ~100 m en 10 s (~10.0 m/s): supera HIKING (6.0 m/s), pero pasa CYCLING (35.0 m/s)
        TrackPoint p1 = new TrackPoint(-32.890900, -68.840000, 1005.0, t0.plusSeconds(10));

        GpxRoute parsedRoute = new GpxRoute("ridge-profile", "Ridge Profile Test", List.of(p0, p1));
        GpxParser stubParser = (path, id) -> parsedRoute;

        Map<String, GpxRoute> store = new HashMap<>();
        RouteRepository inMemoryRepo = new RouteRepository() {
            @Override public void save(GpxRoute route) { store.put(route.id(), route); }
            @Override public Optional<GpxRoute> findById(String id) { return Optional.ofNullable(store.get(id)); }
            @Override public List<String> findAllIds() { return List.copyOf(store.keySet()); }
            @Override public boolean deleteById(String id) { return store.remove(id) != null; }
        };

        IngestGpxRouteUseCase useCase = new IngestGpxRouteUseCase(
                stubParser,
                new GeodesicCalculator(),
                inMemoryRepo
        );

        IngestionResult hikingResult = useCase.ingest(Path.of("dummy.gpx"), "ridge-profile", ActivityProfile.HIKING);
        assertThat(hikingResult.rawPointCount()).isEqualTo(2);
        assertThat(hikingResult.validPointCount()).isEqualTo(1);
        assertThat(hikingResult.filteredPointCount()).isEqualTo(1);
        assertThat(store.get("ridge-profile").points()).containsExactly(p0);

        IngestionResult cyclingResult = useCase.ingest(Path.of("dummy.gpx"), "ridge-profile", ActivityProfile.CYCLING);
        assertThat(cyclingResult.rawPointCount()).isEqualTo(2);
        assertThat(cyclingResult.validPointCount()).isEqualTo(2);
        assertThat(cyclingResult.filteredPointCount()).isEqualTo(0);
        assertThat(store.get("ridge-profile").points()).containsExactly(p0, p1);
    }
}
