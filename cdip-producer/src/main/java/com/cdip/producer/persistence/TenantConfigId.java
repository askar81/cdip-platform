package com.cdip.producer.persistence;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Composite key: {@code client_id = "*"} is the tenant's default row. */
@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class TenantConfigId implements Serializable {

    public static final String DEFAULT_CLIENT_ID = "*";

    @Column(name = "tenant_id")
    private String tenantId;

    @Column(name = "client_id")
    private String clientId;

    public static TenantConfigId defaultsFor(String tenantId) {
        return new TenantConfigId(tenantId, DEFAULT_CLIENT_ID);
    }
}
