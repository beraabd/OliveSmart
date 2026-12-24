package com.olivesmart.service;

import com.olivesmart.dto.VarietyRequest;
import com.olivesmart.dto.VarietyResponse;
import com.olivesmart.entity.Variety;
import com.olivesmart.exception.ApiException;
import com.olivesmart.repository.VarietyRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class VarietyService {

    private final VarietyRepository varietyRepository;

    public VarietyService(VarietyRepository varietyRepository) {
        this.varietyRepository = varietyRepository;
    }

    @Transactional(readOnly = true)
    public List<VarietyResponse> findAll() {
        return varietyRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public VarietyResponse create(VarietyRequest request) {
        String name = request.name().trim();
        if (varietyRepository.existsByNameIgnoreCase(name)) {
            throw new ApiException(HttpStatus.CONFLICT, "Cette variété existe déjà : " + name);
        }
        Variety variety = new Variety(name, request.description(), request.typicalUse());
        return toResponse(varietyRepository.save(variety));
    }

    private VarietyResponse toResponse(Variety variety) {
        return new VarietyResponse(
                variety.getId(),
                variety.getName(),
                variety.getDescription(),
                variety.getTypicalUse()
        );
    }
}
