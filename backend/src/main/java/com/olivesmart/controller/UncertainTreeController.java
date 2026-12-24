package com.olivesmart.controller;

import com.olivesmart.dto.TreeResponse;
import com.olivesmart.service.TreeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/trees")
@Tag(name = "Vérification humaine", description = "File des oliviers classés 'variété incertaine' à valider")
public class UncertainTreeController {

    private final TreeService treeService;

    public UncertainTreeController(TreeService treeService) {
        this.treeService = treeService;
    }

    @GetMapping("/uncertain")
    @Operation(summary = "Lister les oliviers nécessitant une vérification humaine de variété")
    public List<TreeResponse> uncertainTrees() {
        return treeService.findUncertain();
    }
}
