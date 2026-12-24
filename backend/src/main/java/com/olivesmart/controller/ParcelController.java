package com.olivesmart.controller;

import com.olivesmart.dto.ParcelRequest;
import com.olivesmart.dto.ParcelResponse;
import com.olivesmart.service.ParcelService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/parcels")
@Tag(name = "Parcelles", description = "Gestion CRUD des parcelles oléicoles avec géométrie PostGIS")
public class ParcelController {

    private final ParcelService parcelService;

    public ParcelController(ParcelService parcelService) {
        this.parcelService = parcelService;
    }

    @GetMapping
    @Operation(summary = "Lister toutes les parcelles (avec GeoJSON et surface en hectares)")
    public List<ParcelResponse> findAll() {
        return parcelService.findAll();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Récupérer une parcelle par son ID")
    public ParcelResponse findById(@PathVariable Long id) {
        return parcelService.findById(id);
    }

    @PostMapping
    @Operation(summary = "Créer une parcelle (surface calculée automatiquement par PostGIS)")
    public ResponseEntity<ParcelResponse> create(@Valid @RequestBody ParcelRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(parcelService.create(request));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Mettre à jour une parcelle")
    public ParcelResponse update(@PathVariable Long id, @Valid @RequestBody ParcelRequest request) {
        return parcelService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une parcelle et ses arbres associés")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        parcelService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
