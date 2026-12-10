package com.cdip.producer.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** One event type the catalog recognises (section 4). Not a Java enum: rows, not constants. */
@Entity
@Table(name = "event_type_catalog")
@Getter
@Setter
@NoArgsConstructor
public class EventTypeCatalogEntry {

    @Id
    @Column(name = "code")
    private String code;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "active", nullable = false)
    private boolean active;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
}
