package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.WorkforceShiftEntity;

public interface WorkforceShiftRepository extends JpaRepository<WorkforceShiftEntity, Long> {
}
