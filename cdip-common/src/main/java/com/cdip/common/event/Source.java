package com.cdip.common.event;

/**
 * Lineage of a canonical event: where it came from and how it was mapped. Part of the envelope
 * (no PHI).
 *
 * @param format         {@code HL7V2 | FHIR | CCDA | CSV | XLSX | FIXED}, matching {@code feed_config.format}
 * @param feedId         the feed_config row that matched the inbound file
 * @param mappingVersion mapping/version used to produce this event, so staging can tell old and new shapes apart
 * @param fileId         the inbound file (name + claim timestamp, or a content checksum)
 * @param recordRef      position of the record inside the file, e.g. "3.1" (message 3, patient 1) or a row number
 * @param sourceRecordId natural key from the source: MSH-10, FHIR id+version, CDA document id, feed-defined id
 */
public record Source(
        String format,
        String feedId,
        String mappingVersion,
        String fileId,
        String recordRef,
        String sourceRecordId) {
}
