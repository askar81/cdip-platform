package com.cdip.producer.service;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import com.cdip.producer.validate.StagedVisit;
import com.cdip.producer.validate.ValidationReferenceData;

/**
 * Production {@link ValidationReferenceData}: staged-visit lookups query {@code cdip_visit} /
 * {@code cdip_staging_record} directly with {@link JdbcTemplate} (plain SQL, not a full JPA
 * entity mapping of the consumer's clinical model, since this service only ever reads three
 * columns); code-set and ZIP/state checks use the in-memory sample tables in this package.
 */
@Service
public class DefaultValidationReferenceData implements ValidationReferenceData {

    private static final Pattern DEFAULT_MRN_PATTERN = Pattern.compile("^[A-Za-z0-9]{3,20}$");

    private static final String FIND_VISIT_SQL = """
            SELECT v.visit_number, v.admit_at, v.discharge_at
              FROM cdip_visit v
              JOIN cdip_staging_record s ON s.id = v.staging_record_id
             WHERE s.tenant_id = ? AND s.facility_id = ? AND s.mrn = ? AND v.visit_number = ?
             ORDER BY s.processed_at DESC
             LIMIT 1
            """;

    private static final String HAS_ANY_VISIT_SQL = """
            SELECT EXISTS (
                SELECT 1 FROM cdip_visit v
                JOIN cdip_staging_record s ON s.id = v.staging_record_id
               WHERE s.tenant_id = ? AND s.facility_id = ? AND s.mrn = ?
            )
            """;

    private final JdbcTemplate jdbcTemplate;

    public DefaultValidationReferenceData(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public Optional<StagedVisit> findStagedVisit(String tenantId, String facilityId, String mrn, String visitNumber) {
        try {
            return Optional.ofNullable(jdbcTemplate.queryForObject(FIND_VISIT_SQL,
                    (rs, rowNum) -> new StagedVisit(
                            rs.getString("visit_number"),
                            toInstant(rs.getTimestamp("admit_at")),
                            toInstant(rs.getTimestamp("discharge_at"))),
                    tenantId, facilityId, mrn, visitNumber));
        } catch (EmptyResultDataAccessException e) {
            return Optional.empty();
        }
    }

    @Override
    public boolean hasAnyStagedVisit(String tenantId, String facilityId, String mrn) {
        Boolean exists = jdbcTemplate.queryForObject(HAS_ANY_VISIT_SQL, Boolean.class, tenantId, facilityId, mrn);
        return Boolean.TRUE.equals(exists);
    }

    @Override
    public boolean isValidIcd10Cm(String code, LocalDate serviceDate) {
        return ReferenceCodeSets.isValid(ReferenceCodeSets.ICD10_CM, code, serviceDate);
    }

    @Override
    public boolean isValidCptHcpcs(String code, LocalDate serviceDate) {
        return ReferenceCodeSets.isValid(ReferenceCodeSets.CPT_HCPCS, code, serviceDate);
    }

    @Override
    public boolean isValidLoinc(String code, LocalDate serviceDate) {
        return ReferenceCodeSets.isValid(ReferenceCodeSets.LOINC, code, serviceDate);
    }

    @Override
    public boolean isValidUsZipAndState(String zip, String state) {
        return UsZipStateRanges.isValid(zip, state);
    }

    @Override
    public Pattern mrnPatternFor(String facilityId) {
        return DEFAULT_MRN_PATTERN;
    }

    private static java.time.Instant toInstant(Timestamp timestamp) {
        return timestamp == null ? null : timestamp.toInstant();
    }
}
