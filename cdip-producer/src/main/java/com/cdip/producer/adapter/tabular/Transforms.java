package com.cdip.producer.adapter.tabular;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/**
 * Applies one {@code feed_field_mapping.transform} spec to a raw cell value, before the result is
 * handed to the matching scratch field setter. Every transform returns a normalised string (ISO
 * date, plain-string decimal, or the mapped code) so the scratch classes only ever parse one
 * format per Java type, regardless of how the source feed spelled it.
 * <p>
 * {@code code-map} draws on a small set of common demo maps (section 3 lists {@code trim | date:
 * <pattern> | code-map:<name> | decimal:<scale>} but does not specify the maps themselves); a
 * tenant-configurable code-map table is a natural follow-up once a real feed needs one.
 */
final class Transforms {

    private static final Map<String, Map<String, String>> CODE_MAPS = Map.of(
            "sex", Map.of("1", "M", "2", "F", "0", "U", "9", "U", "M", "M", "F", "F"),
            "patient-class", Map.of("1", "I", "2", "O", "3", "E"));

    private Transforms() {
    }

    static String apply(String transform, String rawValue) {
        if (rawValue == null) {
            return null;
        }
        if (transform == null || transform.isBlank()) {
            return rawValue;
        }
        if ("trim".equals(transform)) {
            return rawValue.trim();
        }
        if (transform.startsWith("date:")) {
            return date(transform.substring("date:".length()), rawValue);
        }
        if (transform.startsWith("decimal:")) {
            return decimal(transform.substring("decimal:".length()), rawValue);
        }
        if (transform.startsWith("code-map:")) {
            return codeMap(transform.substring("code-map:".length()), rawValue);
        }
        return rawValue;
    }

    private static String date(String pattern, String rawValue) {
        try {
            LocalDate parsed = LocalDate.parse(rawValue.trim(), DateTimeFormatter.ofPattern(pattern));
            return parsed.toString();
        } catch (RuntimeException e) {
            return rawValue;
        }
    }

    private static String decimal(String scaleSpec, String rawValue) {
        try {
            int scale = Integer.parseInt(scaleSpec.trim());
            return new BigDecimal(rawValue.trim()).setScale(scale, RoundingMode.HALF_UP).toPlainString();
        } catch (RuntimeException e) {
            return rawValue;
        }
    }

    private static String codeMap(String mapName, String rawValue) {
        Map<String, String> map = CODE_MAPS.get(mapName);
        if (map == null) {
            return rawValue;
        }
        return map.getOrDefault(rawValue.trim(), rawValue);
    }
}
