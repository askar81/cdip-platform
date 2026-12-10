package com.cdip.common.event;

import java.time.Instant;

import com.cdip.common.crypto.EncryptedBody;

/**
 * What actually travels as the Kafka record value: the envelope in clear, plus the encrypted
 * body. Routing, dedup and dashboards can read every field here without touching KMS; only the
 * Staging service calls {@link com.cdip.common.crypto.EnvelopeCrypto#decrypt} on
 * {@link #encryptedBody()}.
 */
public record CdipWireEvent(
        String schemaVersion,
        String eventType,
        String trackingId,
        String tenantId,
        String facilityId,
        Source source,
        Instant occurredAt,
        Instant receivedAt,
        String contentHash,
        String keyId,
        EncryptedBody encryptedBody) {

    public static CdipWireEvent of(CanonicalEvent event, EncryptedBody encryptedBody) {
        return new CdipWireEvent(event.schemaVersion(), event.eventType(), event.trackingId(),
                event.tenantId(), event.facilityId(), event.source(), event.occurredAt(),
                event.receivedAt(), event.contentHash(), event.keyId(), encryptedBody);
    }
}
