package com.cdip.producer.validate;

import java.time.Period;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.common.event.body.Charge;
import com.cdip.common.event.body.Coverage;
import com.cdip.common.event.body.Diagnosis;
import com.cdip.common.event.body.Encounter;
import com.cdip.common.event.body.Patient;

import static com.cdip.producer.validate.RuleSupport.configurable;
import static com.cdip.producer.validate.RuleSupport.isBlank;

/** Layer 4: business rules (BUS-01..12). Mostly warn; severity is per-tenant configurable. */
final class BusRules {

    static final List<ValidationRule> ALL = List.of(

            configurable("BUS-01", (e, ctx) -> ctx.expectedFacilityId() == null
                    || ctx.expectedFacilityId().equals(e.facilityId()),
                    (e, ctx) -> "facilityId " + e.facilityId() + " does not belong to the feed's tenant/facility registration"),

            configurable("BUS-02", (e, ctx) -> {
                Encounter enc = e.body().encounter();
                return enc == null || enc.admitAt() == null || enc.dischargeAt() == null
                        || enc.dischargeAt().isAfter(enc.admitAt());
            }, (e, ctx) -> "dischargeAt is not after admitAt"),

            configurable("BUS-03", (e, ctx) -> {
                if (!isTransferOrDischarge(e.eventType())) {
                    return true;
                }
                String visitNumber = visitNumber(e);
                if (isBlank(visitNumber)) {
                    return true; // REQ-08 already rejects this; nothing more to say here
                }
                return ctx.referenceData()
                        .findStagedVisit(e.tenantId(), e.facilityId(), patient(e).mrn(), visitNumber)
                        .isPresent();
            }, (e, ctx) -> "Visit " + visitNumber(e) + " is not staged yet (out of order)"),

            configurable("BUS-04", (e, ctx) -> !EventTypeClassification.CANCEL_EVENT_TYPES.contains(e.eventType())
                    || ctx.referenceData().hasAnyStagedVisit(e.tenantId(), e.facilityId(), patient(e).mrn()),
                    (e, ctx) -> e.eventType() + " names a patient with no staged visit to cancel"),

            configurable("BUS-05", (e, ctx) -> !KnownEventTypes.PATIENTS_MERGED.equals(e.eventType())
                    || isBlank(patient(e).priorMrn()) || !patient(e).priorMrn().equals(patient(e).mrn()),
                    (e, ctx) -> "priorMrn equals the surviving MRN"),

            configurable("BUS-06", (e, ctx) -> {
                LocalDateOrNull dob = LocalDateOrNull.of(patient(e));
                if (dob.value() == null) {
                    return true;
                }
                int age = Period.between(dob.value(), e.occurredAt().atZone(ZoneOffset.UTC).toLocalDate()).getYears();
                return age >= 0 && age <= 120;
            }, (e, ctx) -> "Age is outside 0-120"),

            configurable("BUS-07", (e, ctx) -> e.body().charges().stream().allMatch(BusRules::isPositiveUnlessCredit),
                    (e, ctx) -> "Charge amount is not above zero and is not a credit"),

            configurable("BUS-08", (e, ctx) -> {
                Encounter enc = e.body().encounter();
                if (enc == null || enc.admitAt() == null) {
                    return true;
                }
                return e.body().charges().stream().allMatch(c -> isWithinVisit(c, enc));
            }, (e, ctx) -> "Charge service date falls outside the visit"),

            configurable("BUS-09", (e, ctx) -> {
                Set<String> knownDiagnosisCodes = diagnosisCodes(e);
                return e.body().charges().stream().allMatch(c -> c.diagnosisCodes() == null
                        || c.diagnosisCodes().stream().allMatch(knownDiagnosisCodes::contains));
            }, (e, ctx) -> "A charge's diagnosis pointer does not resolve to a diagnosis on this event"),

            configurable("BUS-10", (e, ctx) -> e.body().coverages().stream().allMatch(BusRules::isValidCoverageWindow),
                    (e, ctx) -> "Coverage effective date is not before its expiration date"),

            configurable("BUS-11", (e, ctx) -> hasUniqueSetIds(e), (e, ctx) -> "Set IDs are not unique within a repeating list"),

            configurable("BUS-12", (e, ctx) -> e.occurredAt() == null
                    || !e.occurredAt().isBefore(ctx.clock().instant().minus(ctx.tenantConfig().lateArrivalDays(), ChronoUnit.DAYS)),
                    (e, ctx) -> "Event is older than " + ctx.tenantConfig().lateArrivalDays() + " days (late arrival)"));

    private static Patient patient(CanonicalEvent event) {
        return event.body().patient();
    }

    private static String visitNumber(CanonicalEvent event) {
        Encounter encounter = event.body().encounter();
        return encounter == null ? null : encounter.visitNumber();
    }

    private static boolean isTransferOrDischarge(String eventType) {
        return KnownEventTypes.PATIENT_TRANSFERRED.equals(eventType) || KnownEventTypes.PATIENT_DISCHARGED.equals(eventType);
    }

    private static boolean isPositiveUnlessCredit(Charge charge) {
        if (charge.amount() == null) {
            return true;
        }
        boolean isCredit = "CD".equalsIgnoreCase(charge.transactionType());
        return isCredit || charge.amount().signum() > 0;
    }

    private static boolean isWithinVisit(Charge charge, Encounter encounter) {
        if (charge.serviceDate() == null) {
            return true;
        }
        boolean afterAdmit = !charge.serviceDate().isBefore(encounter.admitAt());
        boolean beforeDischarge = encounter.dischargeAt() == null || !charge.serviceDate().isAfter(encounter.dischargeAt());
        return afterAdmit && beforeDischarge;
    }

    private static Set<String> diagnosisCodes(CanonicalEvent event) {
        Set<String> codes = new HashSet<>();
        for (Diagnosis d : event.body().diagnoses()) {
            if (!isBlank(d.code())) {
                codes.add(d.code());
            }
        }
        return codes;
    }

    private static boolean isValidCoverageWindow(Coverage coverage) {
        return coverage.effectiveDate() == null || coverage.expirationDate() == null
                || coverage.effectiveDate().isBefore(coverage.expirationDate());
    }

    private static boolean hasUniqueSetIds(CanonicalEvent event) {
        return hasUniqueSetIds(event.body().contacts(), c -> c.setId())
                && hasUniqueSetIds(event.body().coverages(), c -> c.setId())
                && hasUniqueSetIds(event.body().diagnoses(), d -> d.setId())
                && hasUniqueSetIds(event.body().procedures(), p -> p.setId())
                && hasUniqueSetIds(event.body().charges(), c -> c.setId())
                && hasUniqueSetIds(event.body().allergies(), a -> a.setId())
                && hasUniqueSetIds(event.body().observations(), o -> o.setId());
    }

    private static <T> boolean hasUniqueSetIds(List<T> items, Function<T, Integer> setIdOf) {
        Set<Integer> seen = new HashSet<>();
        for (T item : items) {
            Integer setId = setIdOf.apply(item);
            if (setId != null && !seen.add(setId)) {
                return false;
            }
        }
        return true;
    }

    /** Small helper so the BUS-06 lambda reads as one line. */
    private record LocalDateOrNull(java.time.LocalDate value) {
        static LocalDateOrNull of(Patient patient) {
            return new LocalDateOrNull(patient.dateOfBirth());
        }
    }

    private BusRules() {
    }
}
