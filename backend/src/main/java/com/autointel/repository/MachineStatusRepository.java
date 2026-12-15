package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.MachineStatusEntity;

public interface MachineStatusRepository extends JpaRepository<MachineStatusEntity, Long> {
}
