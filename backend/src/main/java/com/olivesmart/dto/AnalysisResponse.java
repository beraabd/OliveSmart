package com.olivesmart.dto;

import java.time.Instant;

public record AnalysisResponse(
        Long id,
        Long parcelId,
        String type,
        String status,
        String imagePath,
        Integer detectedCount,
        String errorMessage,
        String resultJson,
        Instant createdAt
) {
}
