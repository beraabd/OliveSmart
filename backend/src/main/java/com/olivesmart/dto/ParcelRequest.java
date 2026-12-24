package com.olivesmart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Requête de création ou mise à jour d'une parcelle.
 * coordinates : liste de points [longitude, latitude] formant le contour de la parcelle.
 */
public record ParcelRequest(
        @NotBlank(message = "Le nom de la parcelle est obligatoire")
        @Size(max = 150)
        String name,

        @Size(max = 255)
        String locationLabel,

        @NotEmpty(message = "Les coordonnées du polygone sont obligatoires")
        @Size(min = 3, message = "Un polygone doit contenir au moins 3 sommets")
        List<List<Double>> coordinates
) {
}
