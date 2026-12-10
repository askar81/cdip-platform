package com.cdip.producer.persistence;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import com.cdip.common.event.SourceFormat;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * One registered feed (section 2): which path pattern it owns, its format and mapping version.
 * Read-only from this service's point of view; rows are managed directly in the database until
 * an admin tool exists.
 */
@Entity
@Table(name = "feed_config")
@Getter
@Setter
@NoArgsConstructor
public class FeedConfig {

    @Id
    @Column(name = "id")
    private UUID id;

    @Column(name = "tenant_id", nullable = false)
    private String tenantId;

    @Column(name = "facility_id", nullable = false)
    private String facilityId;

    @Column(name = "feed_id", nullable = false, unique = true)
    private String feedId;

    @Column(name = "path_pattern", nullable = false)
    private String pathPattern;

    @Enumerated(EnumType.STRING)
    @Column(name = "format", nullable = false)
    private SourceFormat format;

    @Column(name = "mapping_version", nullable = false)
    private String mappingVersion;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type_mode", nullable = false)
    private EventTypeMode eventTypeMode;

    @Column(name = "fixed_event_type")
    private String fixedEventType;

    @Enumerated(EnumType.STRING)
    @Column(name = "resend_policy", nullable = false)
    private ResendPolicy resendPolicy;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public enum EventTypeMode { FIXED, COLUMN }

    public enum ResendPolicy { SKIP, STAGE_FLAGGED }
}
