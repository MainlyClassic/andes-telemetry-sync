package com.example.telemetry.domain.port.out;

import com.example.telemetry.domain.model.GpxRoute;

import java.nio.file.Path;

public interface GpxParser {
    GpxRoute parse(Path gpxFile, String routeId);
}
