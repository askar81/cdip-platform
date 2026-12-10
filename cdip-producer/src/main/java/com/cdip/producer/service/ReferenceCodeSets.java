package com.cdip.producer.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Sample ICD-10-CM / CPT-HCPCS / LOINC reference data for FMT-09/10/11, each code with its
 * effective date range. The real code sets (tens of thousands of codes, update quarterly per
 * CMS/NLM) are licensed and far too large to embed; this is a small, real sample that exercises
 * the effective-dating logic correctly and is meant to be swapped for a real reference-table
 * load (e.g. from CMS/NLM files into a database table) in a later phase.
 */
final class ReferenceCodeSets {

    private record CodeEntry(String code, LocalDate effectiveFrom, LocalDate effectiveTo) {
        boolean coversAt(LocalDate date) {
            return !date.isBefore(effectiveFrom) && (effectiveTo == null || !date.isAfter(effectiveTo));
        }
    }

    private static final LocalDate ICD10_CM_START = LocalDate.of(2015, 10, 1);

    static final Map<String, List<CodeEntry>> ICD10_CM = indexBy(List.of(
            new CodeEntry("R07.9", ICD10_CM_START, null),
            new CodeEntry("E11.9", ICD10_CM_START, null),
            new CodeEntry("I10", ICD10_CM_START, null),
            new CodeEntry("J18.9", ICD10_CM_START, null),
            new CodeEntry("Z00.00", ICD10_CM_START, null)));

    static final Map<String, List<CodeEntry>> CPT_HCPCS = indexBy(List.of(
            new CodeEntry("99284", LocalDate.of(1990, 1, 1), null),
            new CodeEntry("99213", LocalDate.of(1990, 1, 1), null),
            new CodeEntry("80053", LocalDate.of(1990, 1, 1), null),
            new CodeEntry("71045", LocalDate.of(1990, 1, 1), null),
            new CodeEntry("G0463", LocalDate.of(2014, 1, 1), null)));

    static final Map<String, List<CodeEntry>> LOINC = indexBy(List.of(
            new CodeEntry("8480-6", LocalDate.of(2000, 1, 1), null),
            new CodeEntry("8462-4", LocalDate.of(2000, 1, 1), null),
            new CodeEntry("2160-0", LocalDate.of(2000, 1, 1), null),
            new CodeEntry("718-7", LocalDate.of(2000, 1, 1), null),
            new CodeEntry("2345-7", LocalDate.of(2000, 1, 1), null)));

    static boolean isValid(Map<String, List<CodeEntry>> table, String code, LocalDate serviceDate) {
        List<CodeEntry> entries = table.get(code);
        return entries != null && entries.stream().anyMatch(e -> e.coversAt(serviceDate));
    }

    private static Map<String, List<CodeEntry>> indexBy(List<CodeEntry> entries) {
        return entries.stream().collect(java.util.stream.Collectors.groupingBy(CodeEntry::code));
    }

    private ReferenceCodeSets() {
    }
}
