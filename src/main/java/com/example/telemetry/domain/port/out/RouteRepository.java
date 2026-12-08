package com.example.telemetry.domain.port.out;

import com.example.telemetry.domain.model.GpxRoute;

import java.util.List;
import java.util.Optional;

public interface RouteRepository {
    void save(GpxRoute route);
    Optional<GpxRoute> findById(String id);
    List<String> findAllIds();
    boolean deleteById(String id);
}
