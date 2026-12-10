package com.cdip.producer.adapter;

import java.time.Instant;
import java.util.List;

/**
 * Everything a {@link FormatAdapter} needs besides the raw file content: the feed registration
 * (section 2) that matched the file, and the clock time the file was accepted.
 *
 * @param tenantId         owning tenant, from {@code feed_config}
 * @param facilityId       owning facility, from {@code feed_config}
 * @param feedId           the matched feed
 * @param mappingVersion   {@code feed_field_mapping} version in effect for this feed
 * @param sourceFileId     logical file name/id, for {@code Source.fileId} lineage
 * @param receivedAt       when the intake service accepted the file
 * @param fixedEventType   non-null when {@code feed_config.event_type_mode = FIXED}; every record
 *                         in the file gets this event type
 * @param fieldMappings    {@code feed_field_mapping} rows for this feed/version, data-driven
 *                         adapters only (CSV, Excel, fixed-width); empty for HL7/FHIR/C-CDA, which
 *                         map in code and never read this table
 */
public record AdapterContext(
        String tenantId,
        String facilityId,
        String feedId,
        String mappingVersion,
        String sourceFileId,
        Instant receivedAt,
        String fixedEventType,
        List<FieldMapping> fieldMappings) {
}
