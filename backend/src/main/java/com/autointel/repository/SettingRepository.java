package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.SettingEntity;

public interface SettingRepository extends JpaRepository<SettingEntity, String> {
}
