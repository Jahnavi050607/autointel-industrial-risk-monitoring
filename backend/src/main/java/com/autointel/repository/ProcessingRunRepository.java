package com.autointel.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.ProcessingRunEntity;

public interface ProcessingRunRepository extends JpaRepository<ProcessingRunEntity, Long> {
    List<ProcessingRunEntity> findTop20ByOrderByIdDesc();
    Optional<ProcessingRunEntity> findFirstByOrderByIdDesc();
}
