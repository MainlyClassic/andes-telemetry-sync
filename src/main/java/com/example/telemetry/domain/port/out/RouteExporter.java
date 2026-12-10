package com.example.telemetry.domain.port.out;

import com.example.telemetry.domain.model.GpxRoute;

import java.nio.file.Path;

public interface RouteExporter {
    void export(GpxRoute route, Path outputPath);
}
