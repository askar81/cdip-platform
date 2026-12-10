package com.cdip.producer.adapter.hl7;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Parses the HL7 v2 TS type ({@code YYYY[MM[DD[HH[MM[SS]]]]][+/-ZZZZ]}) with no external library.
 * Public: C-CDA's TS data type uses the same encoding, so the C-CDA adapter reuses this rather
 * than duplicating it.
 */
public final class Hl7Dates {

    private static final DateTimeFormatter DATE_ONLY = DateTimeFormatter.ofPattern("yyyyMMdd");

    private Hl7Dates() {
    }

    public static LocalDate parseDate(String ts) {
        String digits = datePart(ts);
        if (digits == null || digits.length() < 8) {
            return null;
        }
        try {
            return LocalDate.parse(digits.substring(0, 8), DATE_ONLY);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static Instant parseInstant(String ts) {
        if (ts == null || ts.isBlank()) {
            return null;
        }
        String trimmed = ts.trim();
        int tzStart = tzOffsetStart(trimmed);
        String body = tzStart < 0 ? trimmed : trimmed.substring(0, tzStart);
        String tz = tzStart < 0 ? null : trimmed.substring(tzStart);
        int dot = body.indexOf('.');
        if (dot >= 0) {
            body = body.substring(0, dot);
        }
        if (body.length() < 8) {
            return null;
        }
        try {
            int year = Integer.parseInt(body.substring(0, 4));
            int month = Integer.parseInt(body.substring(4, 6));
            int day = Integer.parseInt(body.substring(6, 8));
            int hour = body.length() >= 10 ? Integer.parseInt(body.substring(8, 10)) : 0;
            int minute = body.length() >= 12 ? Integer.parseInt(body.substring(10, 12)) : 0;
            int second = body.length() >= 14 ? Integer.parseInt(body.substring(12, 14)) : 0;
            ZoneOffset offset = parseOffset(tz);
            return java.time.LocalDateTime.of(year, month, day, hour, minute, second).toInstant(offset);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String datePart(String ts) {
        if (ts == null || ts.isBlank()) {
            return null;
        }
        String trimmed = ts.trim();
        int tzStart = tzOffsetStart(trimmed);
        String body = tzStart < 0 ? trimmed : trimmed.substring(0, tzStart);
        int dot = body.indexOf('.');
        return dot >= 0 ? body.substring(0, dot) : body;
    }

    /** A +/- after the date/time digits marks a UTC offset; one before index 8 cannot be an offset. */
    private static int tzOffsetStart(String ts) {
        for (int i = ts.length() - 1; i >= 8; i--) {
            char c = ts.charAt(i);
            if (c == '+' || c == '-') {
                return i;
            }
        }
        return -1;
    }

    private static ZoneOffset parseOffset(String tz) {
        if (tz == null || tz.length() < 5) {
            return ZoneOffset.UTC;
        }
        try {
            int hours = Integer.parseInt(tz.substring(1, 3));
            int minutes = Integer.parseInt(tz.substring(3, 5));
            int totalSeconds = (hours * 3600 + minutes * 60) * (tz.charAt(0) == '-' ? -1 : 1);
            return ZoneOffset.ofTotalSeconds(totalSeconds);
        } catch (RuntimeException e) {
            return ZoneOffset.UTC;
        }
    }
}
