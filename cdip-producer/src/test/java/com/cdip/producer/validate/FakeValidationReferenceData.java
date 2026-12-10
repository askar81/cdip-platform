package com.cdip.producer.validate;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/** Test double: everything passes unless explicitly configured otherwise. */
class FakeValidationReferenceData implements ValidationReferenceData {

    private final Map<String, StagedVisit> stagedVisits = new HashMap<>();
    private boolean anyStagedVisit = false;
    private boolean validCodes = true;
    private boolean validZipState = true;

    static String key(String tenantId, String facilityId, String mrn, String visitNumber) {
        return tenantId + "|" + facilityId + "|" + mrn + "|" + visitNumber;
    }

    void stageVisit(String tenantId, String facilityId, String mrn, StagedVisit visit) {
        stagedVisits.put(key(tenantId, facilityId, mrn, visit.visitNumber()), visit);
        anyStagedVisit = true;
    }

    void setValidCodes(boolean validCodes) {
        this.validCodes = validCodes;
    }

    void setValidZipState(boolean validZipState) {
        this.validZipState = validZipState;
    }

    @Override
    public Optional<StagedVisit> findStagedVisit(String tenantId, String facilityId, String mrn, String visitNumber) {
        return Optional.ofNullable(stagedVisits.get(key(tenantId, facilityId, mrn, visitNumber)));
    }

    @Override
    public boolean hasAnyStagedVisit(String tenantId, String facilityId, String mrn) {
        return anyStagedVisit;
    }

    @Override
    public boolean isValidIcd10Cm(String code, LocalDate serviceDate) {
        return validCodes;
    }

    @Override
    public boolean isValidCptHcpcs(String code, LocalDate serviceDate) {
        return validCodes;
    }

    @Override
    public boolean isValidLoinc(String code, LocalDate serviceDate) {
        return validCodes;
    }

    @Override
    public boolean isValidUsZipAndState(String zip, String state) {
        return validZipState;
    }

    @Override
    public Pattern mrnPatternFor(String facilityId) {
        return Pattern.compile("^[A-Za-z0-9]{3,20}$");
    }
}
