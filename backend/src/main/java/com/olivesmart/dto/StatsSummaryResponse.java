package com.olivesmart.dto;

import java.util.List;
import java.util.Map;

public record StatsSummaryResponse(
        long totalParcels,
        double totalAreaHectares,
        long totalTrees,
        long uncertainTreesCount,
        double uncertaintyRatePct,
        double averageDensityPerHectare,
        long totalAnalyses,
        Map<String, Long> analysesByStatus,
        List<NamedCount> treesByVariety,
        List<ParcelStat> parcels
) {
    public record NamedCount(String name, long count) {
    }

    public record ParcelStat(
            Long id,
            String name,
            double areaHectares,
            long treeCount,
            double densityPerHectare
    ) {
    }
}
