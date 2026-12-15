package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.ProductionOrderEntity;

public interface ProductionOrderRepository extends JpaRepository<ProductionOrderEntity, Long> {
}
