package com.olivesmart.repository;

import com.olivesmart.entity.Analysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AnalysisRepository extends JpaRepository<Analysis, Long> {
    List<Analysis> findByParcelIdOrderByCreatedAtDesc(Long parcelId);
}
