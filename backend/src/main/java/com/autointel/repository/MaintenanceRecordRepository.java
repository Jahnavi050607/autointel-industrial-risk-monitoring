package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.MaintenanceRecordEntity;

public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecordEntity, Long> {
}
