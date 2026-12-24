package com.olivesmart.controller;

import com.olivesmart.dto.AnalysisResponse;
import com.olivesmart.service.AiOrchestrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/parcels/{parcelId}")
@Tag(name = "Analyses IA", description = "Orchestration des appels vers FastAPI (détection & variétés)")
public class AnalysisController {

    private final AiOrchestrationService aiOrchestrationService;

    public AnalysisController(AiOrchestrationService aiOrchestrationService) {
        this.aiOrchestrationService = aiOrchestrationService;
    }

    @GetMapping("/analyses")
    @Operation(summary = "Lister l'historique des analyses IA d'une parcelle")
    public List<AnalysisResponse> listAnalyses(@PathVariable Long parcelId) {
        return aiOrchestrationService.findByParcel(parcelId);
    }

    @PostMapping(value = "/detections", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Envoyer une image aérienne (JPG/PNG) pour détection/comptage d'oliviers (bornes GPS optionnelles)")
    public AnalysisResponse detectTrees(
            @PathVariable Long parcelId,
            @RequestPart("image") MultipartFile image,
            @RequestParam(required = false) Double minLat,
            @RequestParam(required = false) Double maxLat,
            @RequestParam(required = false) Double minLon,
            @RequestParam(required = false) Double maxLon) {
        return aiOrchestrationService.requestTreeDetection(parcelId, image, minLat, maxLat, minLon, maxLon);
    }

    @PostMapping(value = "/varieties/classify", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Envoyer une photo de feuille ou fruit (JPG/PNG) pour classification de variété")
    public AnalysisResponse classifyVariety(
            @PathVariable Long parcelId,
            @RequestParam("sampleType") String sampleType,
            @RequestPart("image") MultipartFile image) {
        return aiOrchestrationService.requestVarietyClassification(parcelId, sampleType, image);
    }
}
