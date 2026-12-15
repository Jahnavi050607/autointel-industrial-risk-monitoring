package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.MaterialSupplierEntity;

public interface MaterialSupplierRepository extends JpaRepository<MaterialSupplierEntity, Long> {
}
