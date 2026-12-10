package com.example.telemetry.infrastructure.adapter.out.geojson;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;
import com.example.telemetry.domain.port.out.RouteExporter;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

public class GeoJsonRouteExporter implements RouteExporter {

    @Override
    public void export(GpxRoute route, Path outputPath) {
        Objects.requireNonNull(route, "Route must not be null");
        Objects.requireNonNull(outputPath, "Output path must not be null");

        Path normalized = outputPath.toAbsolutePath().normalize();
        Path parent = normalized.getParent();
        if (parent != null) {
            try {
                Files.createDirectories(parent);
            } catch (IOException e) {
                throw new UncheckedIOException("Failed to create GeoJSON output directory: " + parent, e);
            }
        }

        String geoJson = buildFeatureJson(route);
        try {
            Files.writeString(normalized, geoJson, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write GeoJSON file: " + normalized, e);
        }
    }

    private String buildFeatureJson(GpxRoute route) {
        List<TrackPoint> points = route.points();
        StringBuilder sb = new StringBuilder(128 + points.size() * 48);

        sb.append("{\n");
        sb.append("  \"type\": \"Feature\",\n");
        sb.append("  \"id\": \"").append(escapeJson(route.id())).append("\",\n");
        sb.append("  \"properties\": {\n");
        sb.append("    \"id\": \"").append(escapeJson(route.id())).append("\",\n");
        sb.append("    \"name\": \"").append(escapeJson(route.name())).append("\",\n");
        sb.append("    \"pointCount\": ").append(points.size()).append("\n");
        sb.append("  },\n");
        sb.append("  \"geometry\": {\n");
        sb.append("    \"type\": \"LineString\",\n");
        sb.append("    \"coordinates\": [");

        for (int i = 0; i < points.size(); i++) {
            TrackPoint p = points.get(i);
            if (i > 0) {
                sb.append(',');
            }
            sb.append("\n      [")
              .append(Double.toString(p.longitude())).append(", ")
              .append(Double.toString(p.latitude())).append(", ")
              .append(Double.toString(p.elevationMeters()))
              .append(']');
        }

        if (!points.isEmpty()) {
            sb.append("\n    ");
        }
        sb.append("]\n");
        sb.append("  }\n");
        sb.append("}\n");

        return sb.toString();
    }

    private String escapeJson(String value) {
        StringBuilder escaped = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> escaped.append("\\\"");
                case '\\' -> escaped.append("\\\\");
                case '\b' -> escaped.append("\\b");
                case '\f' -> escaped.append("\\f");
                case '\n' -> escaped.append("\\n");
                case '\r' -> escaped.append("\\r");
                case '\t' -> escaped.append("\\t");
                default -> {
                    if (c < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) c));
                    } else {
                        escaped.append(c);
                    }
                }
            }
        }
        return escaped.toString();
    }
}
