package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.ProductionLogEntity;

public interface ProductionLogRepository extends JpaRepository<ProductionLogEntity, Long> {
}
