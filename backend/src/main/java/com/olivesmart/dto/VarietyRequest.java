package com.olivesmart.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VarietyRequest(
        @NotBlank(message = "Le nom de la variété est obligatoire")
        @Size(max = 100)
        String name,

        @Size(max = 500)
        String description,

        @Size(max = 30)
        String typicalUse
) {
}
