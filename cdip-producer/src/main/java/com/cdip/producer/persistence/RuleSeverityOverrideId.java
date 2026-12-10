package com.cdip.producer.persistence;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class RuleSeverityOverrideId implements Serializable {

    @Column(name = "tenant_id")
    private String tenantId;

    @Column(name = "rule_id")
    private String ruleId;
}
