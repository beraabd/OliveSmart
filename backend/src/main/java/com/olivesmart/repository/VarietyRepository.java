package com.olivesmart.repository;

import com.olivesmart.entity.Variety;
import org.springframework.data.jpa.repository.JpaRepository;

public interface VarietyRepository extends JpaRepository<Variety, Long> {
    boolean existsByNameIgnoreCase(String name);
}
