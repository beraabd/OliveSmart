package com.olivesmart.controller;

import com.olivesmart.dto.VarietyRequest;
import com.olivesmart.dto.VarietyResponse;
import com.olivesmart.service.VarietyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/varieties")
@Tag(name = "Variétés", description = "Référentiel des variétés d'oliviers")
public class VarietyController {

    private final VarietyService varietyService;

    public VarietyController(VarietyService varietyService) {
        this.varietyService = varietyService;
    }

    @GetMapping
    @Operation(summary = "Lister les variétés d'oliviers")
    public List<VarietyResponse> findAll() {
        return varietyService.findAll();
    }

    @PostMapping
    @Operation(summary = "Ajouter une variété d'olivier")
    public ResponseEntity<VarietyResponse> create(@Valid @RequestBody VarietyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(varietyService.create(request));
    }
}
