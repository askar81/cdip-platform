package com.hl7parser.fileprocess.consumer.extract.clinical;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import ca.uhn.hl7v2.HL7Exception;
import ca.uhn.hl7v2.model.Group;
import ca.uhn.hl7v2.model.Message;
import ca.uhn.hl7v2.model.Segment;
import ca.uhn.hl7v2.model.Structure;
import ca.uhn.hl7v2.util.Terser;

/**
 * Null-safe, never-throwing accessors over HAPI segments, addressed by HL7 field/component numbers.
 * <p>
 * Field numbers (not typed getters) keep the mapping independent of the message structure: a DG1 reads the
 * same whether it sits at the top of an ADT_A01, inside a DFT_P03, or in a GenericMessage. Any value that is
 * absent, blank or malformed comes back as {@code null}, so one bad field never costs the rest of the message.
 */
public final class SegmentValues {

    private SegmentValues() {
    }

    /** Every populated segment in the message, walking all groups (PATIENT, INSURANCE, FINANCIAL, ...). */
    public static List<Segment> populatedSegments(Message message) throws HL7Exception {
        List<Segment> segments = new ArrayList<>();
        collect(message, segments);
        return segments;
    }

    private static void collect(Group group, List<Segment> out) throws HL7Exception {
        for (String name : group.getNames()) {
            for (Structure structure : group.getAll(name)) {
                if (structure instanceof Segment segment) {
                    if (!segment.isEmpty()) {
                        out.add(segment);
                    }
                } else if (structure instanceof Group child) {
                    collect(child, out);
                }
            }
        }
    }

    /** Component {@code component} of the first repetition. */
    public static String value(Segment segment, int field, int component) {
        return value(segment, field, 0, component, 1);
    }

    public static String value(Segment segment, int field, int rep, int component, int subComponent) {
        try {
            // Guard first: asking Terser for a missing repetition would create it.
            if (rep >= segment.getField(field).length) {
                return null;
            }
            String value = Terser.get(segment, field, rep, component, subComponent);
            return value == null || value.isBlank() ? null : value.trim();
        } catch (HL7Exception | RuntimeException e) {
            return null;
        }
    }

    public static int repetitions(Segment segment, int field) {
        try {
            return segment.getField(field).length;
        } catch (HL7Exception | RuntimeException e) {
            return 0;
        }
    }

    /** Component {@code component} of every repetition, joined with ", " (e.g. modifiers, reactions). */
    public static String joined(Segment segment, int field, int component) {
        List<String> values = new ArrayList<>();
        for (int rep = 0; rep < repetitions(segment, field); rep++) {
            String value = value(segment, field, rep, component, 1);
            if (value != null) {
                values.add(value);
            }
        }
        return values.isEmpty() ? null : String.join(", ", values);
    }

    /** Coded element: prefers the text (component 2) and falls back to the code (component 1). */
    public static String codedText(Segment segment, int field) {
        return firstNonNull(value(segment, field, 2), value(segment, field, 1));
    }

    /**
     * Person name as "FAMILY, GIVEN MIDDLE".
     *
     * @param offset 0 for XPN fields (family name in component 1), 1 for XCN fields (component 1 is the ID)
     */
    public static String personName(Segment segment, int field, int offset) {
        String family = value(segment, field, 0, 1 + offset, 1);
        String given = value(segment, field, 0, 2 + offset, 1);
        String middle = value(segment, field, 0, 3 + offset, 1);
        String givenNames = middle == null ? given : (given == null ? middle : given + " " + middle);
        if (family == null) {
            return givenNames;
        }
        return givenNames == null ? family : family + ", " + givenNames;
    }

    /** XTN phone: the formatted number (component 1), else built from area code, local number and extension. */
    public static String phone(Segment segment, int field) {
        for (int rep = 0; rep < repetitions(segment, field); rep++) {
            String formatted = value(segment, field, rep, 1, 1);
            if (formatted != null) {
                return formatted;
            }
            String local = value(segment, field, rep, 7, 1);
            if (local != null) {
                String area = value(segment, field, rep, 6, 1);
                String extension = value(segment, field, rep, 8, 1);
                return (area == null ? "" : "(" + area + ") ") + local + (extension == null ? "" : " x" + extension);
            }
        }
        return null;
    }

    /** XTN email address (component 4) from any repetition. */
    public static String email(Segment segment, int field) {
        for (int rep = 0; rep < repetitions(segment, field); rep++) {
            String email = value(segment, field, rep, 4, 1);
            if (email != null) {
                return email;
            }
        }
        return null;
    }

    /** HL7 DT/DTM to a calendar date; needs at least YYYYMMDD. */
    public static LocalDate date(String hl7) {
        String digits = leadingDigits(hl7);
        if (digits.length() < 8) {
            return null;
        }
        try {
            return LocalDate.parse(digits.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE);
        } catch (DateTimeException e) {
            return null;
        }
    }

    /**
     * HL7 DTM ({@code YYYYMMDD[HH[MM[SS]]][.S][+/-ZZZZ]}) to a local date-time. The offset is dropped;
     * senders are inconsistent about it and staging keeps the raw message for anyone who needs it.
     */
    public static LocalDateTime dateTime(String hl7) {
        LocalDate date = date(hl7);
        if (date == null) {
            return null;
        }
        String digits = leadingDigits(hl7);
        try {
            int hour = digits.length() >= 10 ? Integer.parseInt(digits.substring(8, 10)) : 0;
            int minute = digits.length() >= 12 ? Integer.parseInt(digits.substring(10, 12)) : 0;
            int second = digits.length() >= 14 ? Integer.parseInt(digits.substring(12, 14)) : 0;
            return date.atTime(hour, minute, second);
        } catch (DateTimeException | NumberFormatException e) {
            return date.atStartOfDay();
        }
    }

    public static Integer integer(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static BigDecimal decimal(String value) {
        if (value == null) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public static String firstNonNull(String first, String second) {
        return first != null ? first : second;
    }

    private static String leadingDigits(String value) {
        if (value == null) {
            return "";
        }
        int end = 0;
        while (end < value.length() && Character.isDigit(value.charAt(end))) {
            end++;
        }
        return value.substring(0, end);
    }
}
