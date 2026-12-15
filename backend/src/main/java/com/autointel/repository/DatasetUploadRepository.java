package com.autointel.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.DatasetUploadEntity;

public interface DatasetUploadRepository extends JpaRepository<DatasetUploadEntity, Long> {
    List<DatasetUploadEntity> findTop50ByOrderByIdDesc();
}
