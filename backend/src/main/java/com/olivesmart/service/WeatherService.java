package com.olivesmart.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.olivesmart.dto.WeatherSummaryResponse;
import com.olivesmart.entity.Parcel;
import com.olivesmart.exception.ApiException;
import org.locationtech.jts.geom.Point;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Récupère de vraies données météorologiques par coordonnée GPS via l'API publique
 * NASA POWER (sans clé API) — conformément au cahier des charges OLV-7.
 */
@Service
public class WeatherService {

    private static final DateTimeFormatter NASA_FMT = DateTimeFormatter.BASIC_ISO_DATE;

    private final ParcelService parcelService;
    private final RestClient nasaClient;
    private final ObjectMapper objectMapper;

    public WeatherService(ParcelService parcelService, ObjectMapper objectMapper) {
        this.parcelService = parcelService;
        this.objectMapper = objectMapper;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(6000);
        factory.setReadTimeout(12000);
        this.nasaClient = RestClient.builder()
                .requestFactory(factory)
                .baseUrl("https://power.larc.nasa.gov")
                .build();
    }

    public WeatherSummaryResponse getParcelWeather(Long parcelId) {
        Parcel parcel = parcelService.getEntityOrThrow(parcelId);
        Point centroid = parcel.getBoundary().getCentroid();
        double lat = Math.round(centroid.getY() * 10000.0) / 10000.0;
        double lon = Math.round(centroid.getX() * 10000.0) / 10000.0;

        // NASA POWER a souvent 2 jours de latence sur les données journalières consolidées
        LocalDate endDate = LocalDate.now().minusDays(2);
        LocalDate startDate = endDate.minusDays(6);
        String start = startDate.format(NASA_FMT);
        String end = endDate.format(NASA_FMT);

        String rawJson;
        try {
            rawJson = nasaClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/temporal/daily/point")
                            .queryParam("parameters", "T2M,PRECTOTCORR,RH2M")
                            .queryParam("community", "AG")
                            .queryParam("longitude", lon)
                            .queryParam("latitude", lat)
                            .queryParam("start", start)
                            .queryParam("end", end)
                            .queryParam("format", "JSON")
                            .build())
                    .retrieve()
                    .body(String.class);
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "API NASA POWER temporairement indisponible : " + e.getMessage());
        }

        try {
            JsonNode params = objectMapper.readTree(rawJson)
                    .path("properties")
                    .path("parameter");
            JsonNode t2m = params.path("T2M");
            JsonNode rain = params.path("PRECTOTCORR");
            JsonNode rh = params.path("RH2M");

            List<WeatherSummaryResponse.DailyWeather> days = new ArrayList<>();
            double tempSum = 0;
            int tempCount = 0;
            double rainSum = 0;
            double rhSum = 0;
            int rhCount = 0;

            LocalDate cursor = startDate;
            while (!cursor.isAfter(endDate)) {
                String key = cursor.format(NASA_FMT);
                Double t = readValid(t2m, key);
                Double r = readValid(rain, key);
                Double h = readValid(rh, key);
                if (t != null) {
                    tempSum += t;
                    tempCount++;
                }
                if (r != null) {
                    rainSum += r;
                }
                if (h != null) {
                    rhSum += h;
                    rhCount++;
                }
                days.add(new WeatherSummaryResponse.DailyWeather(cursor.toString(), t, r, h));
                cursor = cursor.plusDays(1);
            }

            double avgTemp = tempCount > 0 ? round1(tempSum / tempCount) : 0.0;
            double totalRain = round1(rainSum);
            double avgRh = rhCount > 0 ? round1(rhSum / rhCount) : 0.0;

            String need;
            String note;
            if (totalRain < 5.0 && avgTemp >= 22.0) {
                need = "HIGH";
                note = "Pluies faibles et températures élevées : irrigation recommandée.";
            } else if (totalRain < 12.0 && avgRh < 65.0) {
                need = "MODERATE";
                note = "Bilan hydrique modéré : surveiller l'humidité du sol.";
            } else {
                need = "LOW";
                note = "Conditions humides ou fraîches : irrigation non prioritaire.";
            }

            return new WeatherSummaryResponse(
                    parcelId,
                    lat,
                    lon,
                    "NASA POWER (AG daily)",
                    startDate.toString(),
                    endDate.toString(),
                    avgTemp,
                    totalRain,
                    avgRh,
                    need,
                    note,
                    days
            );
        } catch (Exception e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "Réponse NASA POWER invalide : " + e.getMessage());
        }
    }

    private Double readValid(JsonNode node, String key) {
        JsonNode v = node.path(key);
        if (v.isMissingNode() || !v.isNumber()) return null;
        double val = v.asDouble();
        // NASA POWER utilise -999 pour les valeurs manquantes
        return val <= -900 ? null : round1(val);
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
