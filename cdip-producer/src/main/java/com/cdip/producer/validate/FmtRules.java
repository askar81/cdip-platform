package com.cdip.producer.validate;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Pattern;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.body.Charge;
import com.cdip.common.event.body.Diagnosis;
import com.cdip.common.event.body.Observation;
import com.cdip.common.event.body.Patient;
import com.cdip.common.event.body.Procedure;

import static com.cdip.producer.validate.RuleSupport.configurable;
import static com.cdip.producer.validate.RuleSupport.isBlank;

/** Layer 3: formats and codes (FMT-01..12). Severity is per-tenant configurable (see RuleCatalog defaults). */
final class FmtRules {

    private static final LocalDate EARLIEST_BIRTH_DATE = LocalDate.of(1900, 1, 1);
    private static final Pattern SEX_CODES = Pattern.compile("^[MFOU]$");
    private static final Pattern SSN_LAST_4 = Pattern.compile("^\\d{4}$");
    private static final Pattern PHONE_DIGITS = Pattern.compile("\\D");

    static final List<ValidationRule> ALL = List.of(

            // Dates arrive already parsed into Instant/LocalDate (Jackson rejects anything that
            // is not ISO 8601 before a CanonicalEvent can even be built, and adapters apply the
            // feed's time zone to a bare source date before that). occurredAt is additionally
            // guaranteed non-null by REQ-03, which runs first. This rule is the explicit, testable
            // record of that contract rather than a dead check.
            configurable("FMT-01", (e, ctx) -> e.occurredAt() != null && e.receivedAt() != null,
                    (e, ctx) -> "occurredAt/receivedAt missing after date parsing"),

            configurable("FMT-02", (e, ctx) -> {
                LocalDate dob = patient(e).dateOfBirth();
                return dob == null || (!dob.isAfter(today(ctx)) && !dob.isBefore(EARLIEST_BIRTH_DATE));
            }, (e, ctx) -> "Birth date is in the future or before 1900"),

            configurable("FMT-03", (e, ctx) -> e.occurredAt() == null
                    || !e.occurredAt().isAfter(ctx.clock().instant().plus(Duration.ofHours(24))),
                    (e, ctx) -> "occurredAt is more than 24h ahead of now"),

            configurable("FMT-04", (e, ctx) -> isBlank(patient(e).sex()) || SEX_CODES.matcher(patient(e).sex()).matches(),
                    (e, ctx) -> "Sex '" + patient(e).sex() + "' is not one of M/F/O/U"),

            configurable("FMT-05", (e, ctx) -> isBlank(patient(e).mrn())
                    || ctx.referenceData().mrnPatternFor(e.facilityId()).matcher(patient(e).mrn()).matches(),
                    (e, ctx) -> "MRN does not match the facility's pattern"),

            configurable("FMT-06", (e, ctx) -> isBlank(patient(e).ssnLast4()) || SSN_LAST_4.matcher(patient(e).ssnLast4()).matches(),
                    (e, ctx) -> "ssnLast4 must be exactly 4 digits (full SSN must not be carried)"),

            configurable("FMT-07", (e, ctx) -> isBlank(patient(e).postalCode()) || isBlank(patient(e).state())
                    || ctx.referenceData().isValidUsZipAndState(patient(e).postalCode(), patient(e).state()),
                    (e, ctx) -> "ZIP " + patient(e).postalCode() + " does not match state " + patient(e).state()),

            configurable("FMT-08", (e, ctx) -> isValidPhone(patient(e).homePhone()) && isValidPhone(patient(e).businessPhone()),
                    (e, ctx) -> "Phone number is not 10 digits"),

            configurable("FMT-09", (e, ctx) -> e.body().diagnoses().stream().allMatch(d -> isValidIcd10(d, e, ctx)),
                    (e, ctx) -> "One or more diagnosis codes are not valid ICD-10-CM on the service date"),

            configurable("FMT-10", (e, ctx) -> e.body().procedures().stream().allMatch(p -> isValidCptHcpcsProcedure(p, e, ctx))
                    && e.body().charges().stream().allMatch(c -> isValidCptHcpcsCharge(c, ctx)),
                    (e, ctx) -> "One or more CPT/HCPCS codes are not valid on the service date"),

            configurable("FMT-11", (e, ctx) -> e.body().observations().stream().allMatch(o -> isValidLoinc(o, e, ctx)),
                    (e, ctx) -> "One or more LOINC codes are not valid on the service date"),

            configurable("FMT-12", (e, ctx) -> e.body().charges().stream().allMatch(FmtRules::hasValidAmountScale),
                    (e, ctx) -> "Charge amount does not have exactly 2 decimal places"));

    private static Patient patient(CanonicalEvent event) {
        return event.body().patient();
    }

    private static LocalDate today(ValidationContext ctx) {
        return LocalDate.now(ctx.clock());
    }

    private static boolean isValidPhone(String phone) {
        return phone == null || PHONE_DIGITS.matcher(phone).replaceAll("").length() == 10;
    }

    private static boolean isValidIcd10(Diagnosis diagnosis, CanonicalEvent event, ValidationContext ctx) {
        if (isBlank(diagnosis.code())) {
            return true;
        }
        LocalDate serviceDate = diagnosis.diagnosedAt() != null
                ? diagnosis.diagnosedAt().atZone(ZoneOffset.UTC).toLocalDate()
                : event.occurredAt().atZone(ZoneOffset.UTC).toLocalDate();
        return ctx.referenceData().isValidIcd10Cm(diagnosis.code(), serviceDate);
    }

    private static boolean isValidCptHcpcsProcedure(Procedure procedure, CanonicalEvent event, ValidationContext ctx) {
        if (isBlank(procedure.code()) || !isCptOrHcpcs(procedure.codeType())) {
            return true;
        }
        Instant at = procedure.performedAt() != null ? procedure.performedAt() : event.occurredAt();
        return ctx.referenceData().isValidCptHcpcs(procedure.code(), at.atZone(ZoneOffset.UTC).toLocalDate());
    }

    private static boolean isValidCptHcpcsCharge(Charge charge, ValidationContext ctx) {
        if (isBlank(charge.code()) || !isCptOrHcpcs(charge.codeType())) {
            return true;
        }
        return ctx.referenceData().isValidCptHcpcs(charge.code(), charge.serviceDate().atZone(ZoneOffset.UTC).toLocalDate());
    }

    private static boolean isCptOrHcpcs(String codeType) {
        return "CPT".equalsIgnoreCase(codeType) || "HCPCS".equalsIgnoreCase(codeType);
    }

    private static boolean isValidLoinc(Observation observation, CanonicalEvent event, ValidationContext ctx) {
        if (isBlank(observation.observationCode()) || !"LOINC".equalsIgnoreCase(observation.codingSystem())) {
            return true;
        }
        Instant at = observation.observedAt() != null ? observation.observedAt() : event.occurredAt();
        return ctx.referenceData().isValidLoinc(observation.observationCode(), at.atZone(ZoneOffset.UTC).toLocalDate());
    }

    private static boolean hasValidAmountScale(Charge charge) {
        return (charge.amount() == null || charge.amount().scale() <= 2)
                && (charge.unitAmount() == null || charge.unitAmount().scale() <= 2);
    }

    private FmtRules() {
    }
}
