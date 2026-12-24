package com.olivesmart.dto;

import java.util.List;

public record WeatherSummaryResponse(
        Long parcelId,
        double latitude,
        double longitude,
        String source,
        String periodStart,
        String periodEnd,
        double avgTemperatureC,
        double totalPrecipitationMm,
        double avgHumidityPct,
        String irrigationNeed,
        String irrigationNote,
        List<DailyWeather> days
) {
    public record DailyWeather(
            String date,
            Double temperatureC,
            Double precipitationMm,
            Double humidityPct
    ) {
    }
}
