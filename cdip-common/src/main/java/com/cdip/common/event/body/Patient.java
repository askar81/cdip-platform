package com.cdip.common.event.body;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Canonical patient demographics. {@code mrn}, {@code familyName} and {@code dateOfBirth} are the
 * only fields required by the JSON Schema; everything else is nullable because not every source
 * format or feed carries it.
 */
public record Patient(
        String mrn,
        String accountNumber,
        String priorMrn,
        String familyName,
        String givenName,
        String middleName,
        String namePrefix,
        String nameSuffix,
        String motherMaidenName,
        LocalDate dateOfBirth,
        String sex,
        String raceCode,
        String raceText,
        String ethnicityCode,
        String ethnicityText,
        String maritalStatus,
        String primaryLanguage,
        String religion,
        String addressLine1,
        String addressLine2,
        String city,
        String state,
        String postalCode,
        String country,
        String county,
        String homePhone,
        String businessPhone,
        String email,
        String ssnLast4,
        Instant deathAt,
        String deathIndicator) {
}
