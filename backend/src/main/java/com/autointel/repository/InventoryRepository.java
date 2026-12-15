package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.InventoryEntity;

public interface InventoryRepository extends JpaRepository<InventoryEntity, Long> {
}
