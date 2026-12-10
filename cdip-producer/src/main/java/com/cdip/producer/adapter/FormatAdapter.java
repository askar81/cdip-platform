package com.cdip.producer.adapter;

import com.cdip.common.event.SourceFormat;

/**
 * Maps one inbound file of a given format into canonical events (section 3). One adapter per
 * {@link SourceFormat}; each enforces its own Layer 1 (STR) structural rules and is otherwise
 * free of Spring, Kafka and JPA - it is pure mapping logic over bytes already read from disk.
 * <p>
 * A file can hold many records (an HL7 batch, a CSV with one row per charge, a multi-sheet
 * workbook); {@link #adapt} returns every canonical event and every structural rejection found,
 * rather than stopping at the first problem, so one bad record never hides the rest of the file.
 */
public interface FormatAdapter {

    SourceFormat format();

    AdapterOutcome adapt(byte[] content, AdapterContext context);
}
