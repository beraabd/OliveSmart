package com.olivesmart.controller;

import com.olivesmart.dto.TreeRequest;
import com.olivesmart.dto.TreeResponse;
import com.olivesmart.service.TreeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/parcels/{parcelId}/trees")
@Tag(name = "Oliviers", description = "Gestion des oliviers géolocalisés d'une parcelle")
public class TreeController {

    private final TreeService treeService;

    public TreeController(TreeService treeService) {
        this.treeService = treeService;
    }

    @GetMapping
    @Operation(summary = "Lister les oliviers d'une parcelle")
    public List<TreeResponse> findByParcel(@PathVariable Long parcelId) {
        return treeService.findByParcel(parcelId);
    }

    @PostMapping
    @Operation(summary = "Ajouter manuellement un olivier géolocalisé dans une parcelle")
    public ResponseEntity<TreeResponse> addManual(
            @PathVariable Long parcelId,
            @Valid @RequestBody TreeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(treeService.addManualTree(parcelId, request));
    }

    @PutMapping("/{treeId}/verify-variety")
    @Operation(summary = "Confirmer manuellement la variété d'un olivier (file de vérification humaine)")
    public TreeResponse verifyVariety(
            @PathVariable Long parcelId,
            @PathVariable Long treeId,
            @RequestParam Long varietyId) {
        return treeService.verifyVariety(parcelId, treeId, varietyId);
    }

    @DeleteMapping("/{treeId}")
    @Operation(summary = "Supprimer un olivier")
    public ResponseEntity<Void> delete(@PathVariable Long parcelId, @PathVariable Long treeId) {
        treeService.delete(parcelId, treeId);
        return ResponseEntity.noContent().build();
    }
}
