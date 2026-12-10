package com.cdip.common.event;

import java.time.Instant;
import java.util.Set;

import com.cdip.common.event.body.Body;

/**
 * The canonical event, in full: envelope (no PHI) plus the PHI-bearing {@link Body}.
 * <p>
 * This is the in-memory shape every format adapter maps into, and the shape validated against
 * {@code cdip-canonical-event.schema.json}. It is never serialized to Kafka as-is: before
 * publishing, the Intake service replaces {@code body} with its encrypted form (see
 * {@link com.cdip.common.event.CdipWireEvent}); the envelope fields below travel unchanged.
 *
 * @param schemaVersion fixed {@code "1.0"} for this version of the canonical model
 * @param eventType     code from the configurable event type catalog (not a Java enum)
 * @param trackingId    deterministic UUID; the end-to-end idempotency key (see the replay dedup check)
 * @param tenantId      owning tenant
 * @param facilityId    sending/owning facility within the tenant
 * @param source        lineage: format, feed, mapping version, file, record position, source record id
 * @param occurredAt    clinical event time (feed time zone applied if the source omitted one)
 * @param receivedAt    when the Intake service accepted the file
 * @param contentHash   SHA-256 of the normalised body, hex-encoded; set once the body is built
 * @param keyId         KMS key id the body was (or will be) encrypted with
 * @param body          PHI payload
 */
public record CanonicalEvent(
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
        Body body) {

    public static final String CURRENT_SCHEMA_VERSION = "1.0";

    /**
     * Versions the staging service must still accept. Today there is only one; when 1.0 is
     * superseded, add the new version here and keep 1.0 until every producer has moved off it.
     */
    public static final Set<String> SUPPORTED_SCHEMA_VERSIONS = Set.of("1.0");

    public CanonicalEvent withContentHashAndKeyId(String contentHash, String keyId) {
        return new CanonicalEvent(schemaVersion, eventType, trackingId, tenantId, facilityId, source,
                occurredAt, receivedAt, contentHash, keyId, body);
    }
}
