package com.example.telemetry.infrastructure.adapter.out.gpx;

import com.example.telemetry.domain.model.GpxRoute;
import com.example.telemetry.domain.model.TrackPoint;
import com.example.telemetry.domain.port.out.GpxParser;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class DeterministicGpxParser implements GpxParser {

    @Override
    public GpxRoute parse(Path gpxFile, String routeId) {
        Objects.requireNonNull(gpxFile, "GPX file path must not be null");
        if (routeId == null || routeId.isBlank()) {
            throw new IllegalArgumentException("Route id must not be blank");
        }
        Path normalized = gpxFile.toAbsolutePath().normalize();
        if (!Files.isRegularFile(normalized)) {
            throw new IllegalArgumentException("GPX file does not exist or is not a regular file: " + normalized);
        }

        try (BufferedReader reader = Files.newBufferedReader(normalized, StandardCharsets.UTF_8)) {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setNamespaceAware(true);

            DocumentBuilder builder = factory.newDocumentBuilder();
            InputSource source = new InputSource(reader);
            source.setEncoding(StandardCharsets.UTF_8.name());
            Document doc = builder.parse(source);
            doc.getDocumentElement().normalize();

            String routeName = extractFirstText(doc, "name");
            if (routeName == null || routeName.isBlank()) {
                routeName = normalized.getFileName().toString();
            }

            NodeList trkpts = doc.getElementsByTagNameNS("*", "trkpt");
            List<TrackPoint> points = new ArrayList<>(trkpts.getLength());

            for (int i = 0; i < trkpts.getLength(); i++) {
                Element el = (Element) trkpts.item(i);
                double lat = parseRequiredDoubleAttr(el, "lat");
                double lon = parseRequiredDoubleAttr(el, "lon");
                double ele = parseElevation(el);
                Instant time = parseRequiredInstant(el);
                points.add(new TrackPoint(lat, lon, ele, time));
            }

            return new GpxRoute(routeId, routeName.trim(), points);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("Failed to parse GPX file: " + normalized, e);
        }
    }

    private String extractFirstText(Document doc, String localName) {
        NodeList nodes = doc.getElementsByTagNameNS("*", localName);
        if (nodes.getLength() == 0) {
            return null;
        }
        return nodes.item(0).getTextContent();
    }

    private double parseRequiredDoubleAttr(Element el, String attrName) {
        String raw = el.getAttribute(attrName);
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Missing required attribute: " + attrName);
        }
        return Double.parseDouble(raw.trim());
    }

    private double parseElevation(Element trkpt) {
        NodeList eleNodes = trkpt.getElementsByTagNameNS("*", "ele");
        if (eleNodes.getLength() == 0) {
            return 0.0;
        }
        String raw = eleNodes.item(0).getTextContent();
        return (raw == null || raw.isBlank()) ? 0.0 : Double.parseDouble(raw.trim());
    }

    private Instant parseRequiredInstant(Element trkpt) {
        NodeList timeNodes = trkpt.getElementsByTagNameNS("*", "time");
        if (timeNodes.getLength() == 0) {
            throw new IllegalArgumentException("Track point is missing required <time> element");
        }
        String raw = timeNodes.item(0).getTextContent();
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Track point <time> element is blank");
        }
        return Instant.parse(raw.trim());
    }
}
