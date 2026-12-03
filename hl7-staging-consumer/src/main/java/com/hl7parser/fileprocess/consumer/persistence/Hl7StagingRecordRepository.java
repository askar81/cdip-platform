package com.hl7parser.fileprocess.consumer.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface Hl7StagingRecordRepository extends JpaRepository<Hl7StagingRecord, UUID> {

    /** One round trip per poll batch to find tracking IDs that were already staged. */
    @Query("select r.trackingId from Hl7StagingRecord r where r.trackingId in :trackingIds")
    Set<String> findExistingTrackingIds(@Param("trackingIds") Collection<String> trackingIds);

    /** Records staged before clinical mapping existed (no hl7_patient row), oldest first. */
    @Query("select r.id from Hl7StagingRecord r where r.patient is null order by r.processedAt")
    List<UUID> findIdsWithoutClinicalDetail();
}
