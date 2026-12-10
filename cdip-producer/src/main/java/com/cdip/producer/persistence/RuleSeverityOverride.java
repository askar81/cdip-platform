package com.cdip.producer.persistence;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** A tenant's override of a Layer 3/4 rule's default severity (section 5). */
@Entity
@Table(name = "rule_severity_override")
@Getter
@Setter
@NoArgsConstructor
public class RuleSeverityOverride {

    @EmbeddedId
    private RuleSeverityOverrideId id;

    @Column(name = "severity", nullable = false)
    private String severity;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
