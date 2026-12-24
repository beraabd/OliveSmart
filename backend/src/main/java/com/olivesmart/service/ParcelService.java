package com.olivesmart.service;

import com.olivesmart.dto.ParcelRequest;
import com.olivesmart.dto.ParcelResponse;
import com.olivesmart.entity.Parcel;
import com.olivesmart.exception.ApiException;
import com.olivesmart.repository.ParcelRepository;
import com.olivesmart.repository.TreeRepository;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Polygon;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ParcelService {

    private final ParcelRepository parcelRepository;
    private final TreeRepository treeRepository;
    private final GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);

    public ParcelService(ParcelRepository parcelRepository, TreeRepository treeRepository) {
        this.parcelRepository = parcelRepository;
        this.treeRepository = treeRepository;
    }

    @Transactional(readOnly = true)
    public List<ParcelResponse> findAll() {
        return parcelRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public ParcelResponse findById(Long id) {
        return toResponse(getEntityOrThrow(id));
    }

    @Transactional
    public ParcelResponse create(ParcelRequest request) {
        Polygon polygon = buildPolygon(request.coordinates());
        Parcel parcel = new Parcel();
        parcel.setName(request.name().trim());
        parcel.setLocationLabel(request.locationLabel());
        parcel.setBoundary(polygon);
        parcel.setAreaHectares(computeAreaHectares(polygon));
        return toResponse(parcelRepository.save(parcel));
    }

    @Transactional
    public ParcelResponse update(Long id, ParcelRequest request) {
        Parcel parcel = getEntityOrThrow(id);
        Polygon polygon = buildPolygon(request.coordinates());
        parcel.setName(request.name().trim());
        parcel.setLocationLabel(request.locationLabel());
        parcel.setBoundary(polygon);
        parcel.setAreaHectares(computeAreaHectares(polygon));
        return toResponse(parcelRepository.save(parcel));
    }

    @Transactional
    public void delete(Long id) {
        Parcel parcel = getEntityOrThrow(id);
        parcelRepository.delete(parcel);
    }

    public Parcel getEntityOrThrow(Long id) {
        return parcelRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Parcelle introuvable (id=" + id + ")"));
    }

    private Polygon buildPolygon(List<List<Double>> rawCoordinates) {
        List<Coordinate> coords = new ArrayList<>();
        for (List<Double> pair : rawCoordinates) {
            if (pair == null || pair.size() < 2 || pair.get(0) == null || pair.get(1) == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Chaque sommet doit contenir [longitude, latitude]");
            }
            double lon = pair.get(0);
            double lat = pair.get(1);
            if (lon < -180 || lon > 180 || lat < -90 || lat > 90) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Coordonnées GPS invalides : longitude [-180,180], latitude [-90,90]");
            }
            coords.add(new Coordinate(lon, lat));
        }

        // Fermer automatiquement le polygone si nécessaire
        Coordinate first = coords.get(0);
        Coordinate last = coords.get(coords.size() - 1);
        if (!first.equals2D(last)) {
            coords.add(new Coordinate(first.x, first.y));
        }

        if (coords.size() < 4) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Un polygone doit contenir au moins 3 sommets distincts");
        }

        LinearRing ring = geometryFactory.createLinearRing(coords.toArray(new Coordinate[0]));
        Polygon polygon = geometryFactory.createPolygon(ring);
        polygon.setSRID(4326);

        if (!polygon.isValid()) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "Le polygone n'est pas géométriquement valide (vérifie que les bords ne se croisent pas)");
        }
        return polygon;
    }

    private double computeAreaHectares(Polygon polygon) {
        Double area = parcelRepository.calculateAreaHectares(polygon.toText());
        if (area == null) {
            return 0.0;
        }
        return Math.round(area * 10000.0) / 10000.0;
    }

    private ParcelResponse toResponse(Parcel parcel) {
        List<List<Double>> coords = new ArrayList<>();
        for (Coordinate c : parcel.getBoundary().getExteriorRing().getCoordinates()) {
            coords.add(List.of(c.x, c.y));
        }

        Map<String, Object> geoJson = new LinkedHashMap<>();
        geoJson.put("type", "Polygon");
        geoJson.put("coordinates", List.of(coords));

        long treeCount = treeRepository.countByParcelId(parcel.getId());

        return new ParcelResponse(
                parcel.getId(),
                parcel.getName(),
                parcel.getLocationLabel(),
                parcel.getAreaHectares(),
                treeCount,
                geoJson,
                coords,
                parcel.getCreatedAt(),
                parcel.getUpdatedAt()
        );
    }
}
