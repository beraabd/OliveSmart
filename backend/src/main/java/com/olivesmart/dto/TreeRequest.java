package com.olivesmart.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record TreeRequest(
        @NotNull(message = "La latitude est obligatoire")
        @Min(-90) @Max(90)
        Double latitude,

        @NotNull(message = "La longitude est obligatoire")
        @Min(-180) @Max(180)
        Double longitude,

        Long varietyId
) {
}
