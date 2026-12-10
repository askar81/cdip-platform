package com.cdip.producer.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EventTypeCatalogRepository extends JpaRepository<EventTypeCatalogEntry, String> {

    List<EventTypeCatalogEntry> findAllByActiveTrue();
}
