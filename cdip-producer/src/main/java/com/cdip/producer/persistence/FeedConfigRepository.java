package com.cdip.producer.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FeedConfigRepository extends JpaRepository<FeedConfig, UUID> {

    List<FeedConfig> findAllByActiveTrue();
}
