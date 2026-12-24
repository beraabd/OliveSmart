package com.olivesmart.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.olivesmart.dto.AnalysisResponse;
import com.olivesmart.entity.Analysis;
import com.olivesmart.entity.Parcel;
import com.olivesmart.entity.Tree;
import com.olivesmart.exception.ApiException;
import com.olivesmart.repository.AnalysisRepository;
import com.olivesmart.repository.TreeRepository;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AiOrchestrationService {

    private static final Set<String> ALLOWED_TYPES = Set.of("image/jpeg", "image/jpg", "image/png");

    private final AnalysisRepository analysisRepository;
    private final TreeRepository treeRepository;
    private final ParcelService parcelService;
    private final RestClient aiServiceRestClient;
    private final ObjectMapper objectMapper;
    private final Path uploadsDir;
    private final GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);

    public AiOrchestrationService(
            AnalysisRepository analysisRepository,
            TreeRepository treeRepository,
            ParcelService parcelService,
            RestClient aiServiceRestClient,
            ObjectMapper objectMapper,
            @Value("${olivesmart.uploads-dir}") String uploadsDir) {
        this.analysisRepository = analysisRepository;
        this.treeRepository = treeRepository;
        this.parcelService = parcelService;
        this.aiServiceRestClient = aiServiceRestClient;
        this.objectMapper = objectMapper;
        this.uploadsDir = Path.of(uploadsDir);
    }

    @Transactional(readOnly = true)
    public List<AnalysisResponse> findByParcel(Long parcelId) {
        parcelService.getEntityOrThrow(parcelId);
        return analysisRepository.findByParcelIdOrderByCreatedAtDesc(parcelId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public AnalysisResponse requestTreeDetection(
            Long parcelId,
            MultipartFile image,
            Double minLat,
            Double maxLat,
            Double minLon,
            Double maxLon) {
        Parcel parcel = parcelService.getEntityOrThrow(parcelId);
        validateImage(image);

        byte[] bytes = readBytes(image);
        String savedPath = saveFile(image, bytes, "detections");

        Analysis analysis = new Analysis();
        analysis.setParcel(parcel);
        analysis.setType("TREE_DETECTION");
        analysis.setStatus("PENDING");
        analysis.setImagePath(savedPath);
        analysis = analysisRepository.save(analysis);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("image", asFileEntity(bytes, image.getOriginalFilename(), image.getContentType()));
        if (minLat != null && maxLat != null && minLon != null && maxLon != null) {
            body.add("min_lat", String.valueOf(minLat));
            body.add("max_lat", String.valueOf(maxLat));
            body.add("min_lon", String.valueOf(minLon));
            body.add("max_lon", String.valueOf(maxLon));
        }

        callFastApi("/detect-trees", body, analysis);
        return toResponse(analysisRepository.save(analysis));
    }

    @Transactional
    public AnalysisResponse requestVarietyClassification(Long parcelId, String sampleType, MultipartFile image) {
        String normalizedType = sampleType == null ? "" : sampleType.trim().toUpperCase();
        if (!normalizedType.equals("LEAF") && !normalizedType.equals("FRUIT")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "sampleType doit être LEAF ou FRUIT");
        }
        Parcel parcel = parcelService.getEntityOrThrow(parcelId);
        validateImage(image);

        byte[] bytes = readBytes(image);
        String savedPath = saveFile(image, bytes, "varieties");

        Analysis analysis = new Analysis();
        analysis.setParcel(parcel);
        analysis.setType("VARIETY_CLASSIFICATION_" + normalizedType);
        analysis.setStatus("PENDING");
        analysis.setImagePath(savedPath);
        analysis = analysisRepository.save(analysis);

        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("image", asFileEntity(bytes, image.getOriginalFilename(), image.getContentType()));
        body.add("sample_type", normalizedType);

        callFastApi("/classify-variety", body, analysis);
        return toResponse(analysisRepository.save(analysis));
    }

    private void callFastApi(String endpoint, MultiValueMap<String, Object> body, Analysis analysis) {
        try {
            String rawJson = aiServiceRestClient.post()
                    .uri(endpoint)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            analysis.setStatus("COMPLETED");
            analysis.setResultJson(rawJson);
            if (rawJson != null) {
                JsonNode node = objectMapper.readTree(rawJson);
                if (node.has("detected_count") && node.get("detected_count").isInt()) {
                    analysis.setDetectedCount(node.get("detected_count").asInt());
                }
                if (node.has("detections") && node.get("detections").isArray()) {
                    saveGeolocatedTrees(analysis.getParcel(), node.get("detections"));
                }
            }
        } catch (RestClientResponseException ex) {
            String errorBody = ex.getResponseBodyAsString();
            analysis.setResultJson(errorBody);

            if (ex.getStatusCode().value() == 503) {
                analysis.setStatus("MODEL_NOT_READY");
            } else {
                analysis.setStatus("FAILED");
            }
            analysis.setErrorMessage(extractMessage(errorBody, "Erreur FastAPI HTTP " + ex.getStatusCode().value()));
        } catch (Exception ex) {
            analysis.setStatus("FAILED");
            analysis.setErrorMessage("Service IA injoignable : " + ex.getMessage());
        }
    }

    private void saveGeolocatedTrees(Parcel parcel, JsonNode detections) {
        for (JsonNode det : detections) {
            if (det.has("latitude") && det.has("longitude")
                    && det.get("latitude").isNumber() && det.get("longitude").isNumber()) {
                double lat = det.get("latitude").asDouble();
                double lon = det.get("longitude").asDouble();
                Point point = geometryFactory.createPoint(new Coordinate(lon, lat));
                point.setSRID(4326);

                Tree tree = new Tree();
                tree.setParcel(parcel);
                tree.setLocation(point);
                tree.setSource("YOLO_DETECTION");
                if (det.has("confidence") && det.get("confidence").isNumber()) {
                    tree.setConfidence(det.get("confidence").asDouble());
                }
                treeRepository.save(tree);
            }
        }
    }

    private String extractMessage(String jsonBody, String fallback) {
        try {
            JsonNode node = objectMapper.readTree(jsonBody);
            if (node.has("message") && node.get("message").isTextual()) {
                return node.get("message").asText();
            }
        } catch (Exception ignored) {
            // Utilise le fallback
        }
        return fallback;
    }

    private void validateImage(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Aucune image fournie");
        }
        String contentType = image.getContentType();
        if (contentType == null || !ALLOWED_TYPES.contains(contentType.toLowerCase())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Format non supporté. Envoie un fichier JPG ou PNG.");
        }
    }

    private byte[] readBytes(MultipartFile image) {
        try {
            return image.getBytes();
        } catch (IOException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Impossible de lire le fichier envoyé");
        }
    }

    private String saveFile(MultipartFile image, byte[] bytes, String subfolder) {
        try {
            Path dir = uploadsDir.resolve(subfolder);
            Files.createDirectories(dir);

            String ext = "image/png".equalsIgnoreCase(image.getContentType()) ? ".png" : ".jpg";
            String filename = UUID.randomUUID() + ext;
            Path target = dir.resolve(filename);
            Files.write(target, bytes);
            return target.toString().replace('\\', '/');
        } catch (IOException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur lors de la sauvegarde de l'image");
        }
    }

    private HttpEntity<ByteArrayResource> asFileEntity(byte[] bytes, String originalFilename, String contentType) {
        String safeName = (originalFilename == null || originalFilename.isBlank()) ? "image.jpg" : originalFilename;
        MediaType mediaType = MediaType.parseMediaType(
                (contentType == null || contentType.isBlank()) ? "image/jpeg" : contentType
        );
        ByteArrayResource resource = new ByteArrayResource(bytes) {
            @Override
            public String getFilename() {
                return safeName;
            }
        };
        HttpHeaders partHeaders = new HttpHeaders();
        partHeaders.setContentType(mediaType);
        partHeaders.setContentDispositionFormData("image", safeName);
        return new HttpEntity<>(resource, partHeaders);
    }

    private AnalysisResponse toResponse(Analysis a) {
        return new AnalysisResponse(
                a.getId(),
                a.getParcel().getId(),
                a.getType(),
                a.getStatus(),
                a.getImagePath(),
                a.getDetectedCount(),
                a.getErrorMessage(),
                a.getResultJson(),
                a.getCreatedAt()
        );
    }
}
