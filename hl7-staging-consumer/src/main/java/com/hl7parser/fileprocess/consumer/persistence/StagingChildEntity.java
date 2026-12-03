package com.hl7parser.fileprocess.consumer.persistence;

import java.util.UUID;

import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

/**
 * Base for rows mapped from repeating segments (NK1, IN1, GT1, DG1, PR1, FT1, AL1, OBX).
 * Column names come from Spring Boot's snake_case naming strategy ({@code setId -> set_id}).
 */
@MappedSuperclass
@Getter
@Setter
public abstract class StagingChildEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staging_record_id", nullable = false, updatable = false)
    private Hl7StagingRecord stagingRecord;

    /** Segment set ID (field 1), the sender's ordinal for the repetition. */
    private Integer setId;
}
