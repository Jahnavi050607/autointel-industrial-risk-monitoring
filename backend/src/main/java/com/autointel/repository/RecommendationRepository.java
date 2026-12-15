package com.autointel.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.RecommendationEntity;

public interface RecommendationRepository extends JpaRepository<RecommendationEntity, Long> {
    Optional<RecommendationEntity> findFirstByRiskKeyAndSourceOrderByIdDesc(String riskKey, String source);
}
