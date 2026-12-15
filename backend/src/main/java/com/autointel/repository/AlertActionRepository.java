package com.autointel.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.AlertActionEntity;

public interface AlertActionRepository extends JpaRepository<AlertActionEntity, Long> {
    List<AlertActionEntity> findTop25ByOrderByIdDesc();
}
