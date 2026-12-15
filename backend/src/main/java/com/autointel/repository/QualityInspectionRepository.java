package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.QualityInspectionEntity;

public interface QualityInspectionRepository extends JpaRepository<QualityInspectionEntity, Long> {
}
