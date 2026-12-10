package com.cdip.producer.persistence;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FeedFieldMappingRepository extends JpaRepository<FeedFieldMapping, UUID> {

    List<FeedFieldMapping> findAllByFeedIdAndMappingVersionOrderBySortOrder(String feedId, String mappingVersion);
}
