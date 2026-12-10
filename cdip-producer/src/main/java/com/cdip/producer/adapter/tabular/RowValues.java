package com.cdip.producer.adapter.tabular;

/**
 * One row's raw cell values, addressed by a {@code feed_field_mapping.source} spec: a CSV header
 * name, an Excel column letter, or a fixed-width {@code "start-end"} range. Each tabular adapter
 * supplies its own implementation; {@link TabularRowMapper} is the shared logic built on top.
 */
public interface RowValues {

    /** @return the raw cell text for this source spec, or null if blank/out of range */
    String get(String source);
}
