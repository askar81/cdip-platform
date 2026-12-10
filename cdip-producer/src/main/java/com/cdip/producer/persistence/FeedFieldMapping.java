package com.cdip.producer.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One canonical field's mapping for a data-driven feed (CSV, Excel, fixed-width). HL7/FHIR/C-CDA
 * adapters map in code and never read this table (section 3).
 */
@Entity
@Table(name = "feed_field_mapping")
@Getter
@Setter
@NoArgsConstructor
public class FeedFieldMapping {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "feed_id", nullable = false)
    private String feedId;

    @Column(name = "mapping_version", nullable = false)
    private String mappingVersion;

    /** Dotted path into the canonical event, e.g. {@code "patient.mrn"}, {@code "charges[].code"}. */
    @Column(name = "canonical_path", nullable = false)
    private String canonicalPath;

    /** CSV: header name. Excel: column letter. Fixed-width: {@code "start-end"} (1-based, inclusive). */
    @Column(name = "source", nullable = false)
    private String source;

    /** {@code trim | date:<pattern> | code-map:<name> | decimal:<scale>}, or null for no transform. */
    @Column(name = "transform")
    private String transform;

    @Column(name = "default_value")
    private String defaultValue;

    @Column(name = "required", nullable = false)
    private boolean required;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
