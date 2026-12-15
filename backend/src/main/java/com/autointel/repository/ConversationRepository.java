package com.autointel.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.ConversationEntity;

public interface ConversationRepository extends JpaRepository<ConversationEntity, Long> {
    List<ConversationEntity> findAllByUserIdOrderByIdDesc(Long userId);
}
