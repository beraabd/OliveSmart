package com.olivesmart.controller;

import com.olivesmart.dto.WeatherSummaryResponse;
import com.olivesmart.service.WeatherService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/parcels/{parcelId}/weather")
@Tag(name = "Météo (NASA POWER)", description = "Données météorologiques réelles et indicateur d'irrigation par parcelle")
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @GetMapping
    @Operation(summary = "Obtenir la météo des 7 derniers jours (NASA POWER) et le besoin en irrigation")
    public WeatherSummaryResponse getParcelWeather(@PathVariable Long parcelId) {
        return weatherService.getParcelWeather(parcelId);
    }
}
