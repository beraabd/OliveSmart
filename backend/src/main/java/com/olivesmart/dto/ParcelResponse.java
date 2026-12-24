package com.olivesmart.dto;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Réponse parcelle incluant le polygone au format GeoJSON standard (compatible Leaflet).
 */
public record ParcelResponse(
        Long id,
        String name,
        String locationLabel,
        Double areaHectares,
        long treeCount,
        Map<String, Object> geometry,
        List<List<Double>> coordinates,
        Instant createdAt,
        Instant updatedAt
) {
}
