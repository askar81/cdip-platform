package com.cdip.consumer.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CdipStagingRecordRepository extends JpaRepository<CdipStagingRecord, UUID> {

    /** One round trip per poll batch to find tracking IDs that were already staged. */
    @Query("select r.trackingId from CdipStagingRecord r where r.trackingId in :trackingIds")
    Set<String> findExistingTrackingIds(@Param("trackingIds") Collection<String> trackingIds);

    /** Records staged before clinical mapping existed (no cdip_patient row), oldest first. */
    @Query("select r.id from CdipStagingRecord r where r.patient is null order by r.processedAt")
    List<UUID> findIdsWithoutClinicalDetail();
}
