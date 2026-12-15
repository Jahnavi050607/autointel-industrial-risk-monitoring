package com.autointel.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.autointel.model.ChatMessageEntity;

public interface ChatMessageRepository extends JpaRepository<ChatMessageEntity, Long> {
}
