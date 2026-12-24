package com.olivesmart.service;

import com.olivesmart.dto.TreeRequest;
import com.olivesmart.dto.TreeResponse;
import com.olivesmart.entity.Parcel;
import com.olivesmart.entity.Tree;
import com.olivesmart.entity.Variety;
import com.olivesmart.exception.ApiException;
import com.olivesmart.repository.TreeRepository;
import com.olivesmart.repository.VarietyRepository;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TreeService {

    private final TreeRepository treeRepository;
    private final ParcelService parcelService;
    private final VarietyRepository varietyRepository;
    private final GeometryFactory geometryFactory = new GeometryFactory(new PrecisionModel(), 4326);

    public TreeService(TreeRepository treeRepository,
                       ParcelService parcelService,
                       VarietyRepository varietyRepository) {
        this.treeRepository = treeRepository;
        this.parcelService = parcelService;
        this.varietyRepository = varietyRepository;
    }

    @Transactional(readOnly = true)
    public List<TreeResponse> findByParcel(Long parcelId) {
        parcelService.getEntityOrThrow(parcelId);
        return treeRepository.findByParcelId(parcelId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public TreeResponse addManualTree(Long parcelId, TreeRequest request) {
        Parcel parcel = parcelService.getEntityOrThrow(parcelId);

        Point point = geometryFactory.createPoint(new Coordinate(request.longitude(), request.latitude()));
        point.setSRID(4326);

        Tree tree = new Tree();
        tree.setParcel(parcel);
        tree.setLocation(point);
        tree.setSource("MANUAL");

        if (request.varietyId() != null) {
            Variety variety = varietyRepository.findById(request.varietyId())
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND,
                            "Variété introuvable (id=" + request.varietyId() + ")"));
            tree.setVariety(variety);
            tree.setVarietyStatus("CONFIRMED");
            tree.setVarietyConfidence(1.0);
        } else {
            tree.setVarietyStatus("UNKNOWN");
        }

        return toResponse(treeRepository.save(tree));
    }

    @Transactional(readOnly = true)
    public List<TreeResponse> findUncertain() {
        return treeRepository.findByVarietyStatus("UNCERTAIN").stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public TreeResponse verifyVariety(Long parcelId, Long treeId, Long varietyId) {
        Tree tree = treeRepository.findById(treeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Olivier introuvable (id=" + treeId + ")"));
        if (!tree.getParcel().getId().equals(parcelId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cet olivier n'appartient pas à cette parcelle");
        }
        Variety variety = varietyRepository.findById(varietyId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Variété introuvable (id=" + varietyId + ")"));
        tree.setVariety(variety);
        tree.setVarietyStatus("CONFIRMED");
        tree.setVarietyConfidence(1.0);
        return toResponse(treeRepository.save(tree));
    }

    @Transactional
    public void delete(Long parcelId, Long treeId) {
        Tree tree = treeRepository.findById(treeId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Olivier introuvable (id=" + treeId + ")"));
        if (!tree.getParcel().getId().equals(parcelId)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Cet olivier n'appartient pas à cette parcelle");
        }
        treeRepository.delete(tree);
    }

    private TreeResponse toResponse(Tree tree) {
        return new TreeResponse(
                tree.getId(),
                tree.getParcel().getId(),
                tree.getLocation().getY(),
                tree.getLocation().getX(),
                tree.getVariety() != null ? tree.getVariety().getId() : null,
                tree.getVariety() != null ? tree.getVariety().getName() : null,
                tree.getVarietyStatus(),
                tree.getVarietyConfidence(),
                tree.getSource(),
                tree.getConfidence(),
                tree.getCreatedAt()
        );
    }
}
