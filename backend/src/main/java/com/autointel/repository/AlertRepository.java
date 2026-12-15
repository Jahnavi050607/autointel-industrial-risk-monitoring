package com.autointel.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.autointel.model.AlertEntity;

public interface AlertRepository extends JpaRepository<AlertEntity, Long> {
    List<AlertEntity> findAllByStatusNotOrderByRiskScoreDescCreatedAtDesc(String status);
    List<AlertEntity> findAllByOrderByCreatedAtDesc();

    @Query("SELECT a.status, COUNT(a) FROM AlertEntity a GROUP BY a.status")
    List<Object[]> countByStatus();
}
