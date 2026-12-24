package com.olivesmart.repository;

import com.olivesmart.entity.Tree;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TreeRepository extends JpaRepository<Tree, Long> {
    List<Tree> findByParcelId(Long parcelId);
    List<Tree> findByVarietyStatus(String varietyStatus);
    long countByParcelId(Long parcelId);
    long countByVarietyStatus(String varietyStatus);
}
