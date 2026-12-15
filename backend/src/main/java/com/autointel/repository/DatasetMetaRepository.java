package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.DatasetMetaEntity;

public interface DatasetMetaRepository extends JpaRepository<DatasetMetaEntity, String> {
}
