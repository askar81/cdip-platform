package com.cdip.producer.validate;

import java.time.LocalDate;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Everything Layer 4 (and some Layer 3) rules need from outside the event itself: staged state
 * in the same database, and reference code tables. A port, so {@code validate} never imports
 * JPA - the real implementation ({@code DefaultValidationReferenceData}, in {@code service})
 * queries the database and in-memory code tables; tests can stub this directly.
 */
public interface ValidationReferenceData {

    /** @return the staged visit for this patient and visit number, if one has been staged already */
    Optional<StagedVisit> findStagedVisit(String tenantId, String facilityId, String mrn, String visitNumber);

    /** @return true if any visit has been staged for this patient at all (used by the cancel rules) */
    boolean hasAnyStagedVisit(String tenantId, String facilityId, String mrn);

    boolean isValidIcd10Cm(String code, LocalDate serviceDate);

    boolean isValidCptHcpcs(String code, LocalDate serviceDate);

    boolean isValidLoinc(String code, LocalDate serviceDate);

    boolean isValidUsZipAndState(String zip, String state);

    /**
     * MRN format for a facility. No facility-specific pattern table exists yet (out of scope for
     * this phase), so every facility gets the same conservative default: 3-20 letters/digits.
     * A later phase can add a per-facility pattern table without changing FMT-05's rule logic.
     */
    Pattern mrnPatternFor(String facilityId);
}
