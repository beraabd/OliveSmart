package com.olivesmart.controller;

import com.olivesmart.dto.StatsSummaryResponse;
import com.olivesmart.entity.Analysis;
import com.olivesmart.entity.Parcel;
import com.olivesmart.entity.Tree;
import com.olivesmart.repository.AnalysisRepository;
import com.olivesmart.repository.ParcelRepository;
import com.olivesmart.repository.TreeRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/stats")
@Tag(name = "Statistiques", description = "Indicateurs agricoles calculés à partir des données réelles en base")
public class StatsController {

    private final ParcelRepository parcelRepository;
    private final TreeRepository treeRepository;
    private final AnalysisRepository analysisRepository;

    public StatsController(
            ParcelRepository parcelRepository,
            TreeRepository treeRepository,
            AnalysisRepository analysisRepository) {
        this.parcelRepository = parcelRepository;
        this.treeRepository = treeRepository;
        this.analysisRepository = analysisRepository;
    }

    @GetMapping("/summary")
    @Transactional(readOnly = true)
    @Operation(summary = "Obtenir le résumé global des indicateurs agricoles")
    public StatsSummaryResponse summary() {
        List<Parcel> parcels = parcelRepository.findAll();
        List<Tree> trees = treeRepository.findAll();
        List<Analysis> analyses = analysisRepository.findAll();

        double totalArea = parcels.stream()
                .mapToDouble(p -> p.getAreaHectares() != null ? p.getAreaHectares() : 0.0)
                .sum();
        totalArea = round2(totalArea);

        long totalTrees = trees.size();
        long uncertainTrees = trees.stream()
                .filter(t -> "UNCERTAIN".equalsIgnoreCase(t.getVarietyStatus()))
                .count();
        double uncertaintyRate = totalTrees > 0 ? round2((uncertainTrees * 100.0) / totalTrees) : 0.0;
        double avgDensity = totalArea > 0 ? round2(totalTrees / totalArea) : 0.0;

        Map<Long, Long> treeCountByParcel = trees.stream()
                .collect(Collectors.groupingBy(t -> t.getParcel().getId(), Collectors.counting()));

        List<StatsSummaryResponse.ParcelStat> parcelStats = parcels.stream()
                .map(p -> {
                    double area = p.getAreaHectares() != null ? round2(p.getAreaHectares()) : 0.0;
                    long count = treeCountByParcel.getOrDefault(p.getId(), 0L);
                    double density = area > 0 ? round2(count / area) : 0.0;
                    return new StatsSummaryResponse.ParcelStat(p.getId(), p.getName(), area, count, density);
                })
                .sorted(Comparator.comparingDouble(StatsSummaryResponse.ParcelStat::areaHectares).reversed())
                .toList();

        Map<String, Long> varietyMap = trees.stream()
                .collect(Collectors.groupingBy(
                        t -> t.getVariety() != null ? t.getVariety().getName() : "Non classifié",
                        LinkedHashMap::new,
                        Collectors.counting()));

        List<StatsSummaryResponse.NamedCount> treesByVariety = varietyMap.entrySet().stream()
                .map(e -> new StatsSummaryResponse.NamedCount(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingLong(StatsSummaryResponse.NamedCount::count).reversed())
                .toList();

        Map<String, Long> analysesByStatus = analyses.stream()
                .collect(Collectors.groupingBy(
                        Analysis::getStatus,
                        LinkedHashMap::new,
                        Collectors.counting()));

        return new StatsSummaryResponse(
                parcels.size(),
                totalArea,
                totalTrees,
                uncertainTrees,
                uncertaintyRate,
                avgDensity,
                analyses.size(),
                analysesByStatus,
                treesByVariety,
                parcelStats
        );
    }

    private double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
