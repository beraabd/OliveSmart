package com.olivesmart.dto;

import java.time.Instant;

public record TreeResponse(
        Long id,
        Long parcelId,
        Double latitude,
        Double longitude,
        Long varietyId,
        String varietyName,
        String varietyStatus,
        Double varietyConfidence,
        String source,
        Double confidence,
        Instant createdAt
) {
}
