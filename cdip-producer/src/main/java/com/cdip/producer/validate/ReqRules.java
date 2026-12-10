package com.cdip.producer.validate;

import java.util.List;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.common.event.body.Charge;
import com.cdip.common.event.body.Encounter;
import com.cdip.common.event.body.Patient;

import static com.cdip.producer.validate.RuleSupport.fixed;
import static com.cdip.producer.validate.RuleSupport.isBlank;

/** Layer 2: required fields on the canonical event (REQ-01..12). Fixed severity, REQ-07 (sex) is the one warn. */
final class ReqRules {

    static final List<ValidationRule> ALL = List.of(
            fixed("REQ-01", Severity.REJECT,
                    (e, ctx) -> !isBlank(e.tenantId()) && !isBlank(e.facilityId()) && !isBlank(e.source().feedId()),
                    (e, ctx) -> "Tenant, facility or feed is missing"),

            fixed("REQ-02", Severity.REJECT,
                    (e, ctx) -> ctx.knownEventType().test(e.eventType()),
                    (e, ctx) -> "eventType '" + e.eventType() + "' is not active in the event type catalog"),

            fixed("REQ-03", Severity.REJECT,
                    (e, ctx) -> e.occurredAt() != null,
                    (e, ctx) -> "occurredAt is missing"),

            fixed("REQ-04", Severity.REJECT,
                    (e, ctx) -> !isBlank(patient(e).mrn()),
                    (e, ctx) -> "MRN is missing"),

            fixed("REQ-05", Severity.REJECT,
                    (e, ctx) -> !isBlank(patient(e).familyName()),
                    (e, ctx) -> "Family name is missing"),

            fixed("REQ-06", Severity.REJECT,
                    (e, ctx) -> patient(e).dateOfBirth() != null,
                    (e, ctx) -> "Birth date is missing"),

            fixed("REQ-07", Severity.WARN,
                    (e, ctx) -> !isBlank(patient(e).sex()),
                    (e, ctx) -> "Sex is missing"),

            fixed("REQ-08", Severity.REJECT,
                    (e, ctx) -> !EventTypeClassification.ENCOUNTER_EVENT_TYPES.contains(e.eventType())
                            || !isBlank(visitNumber(e)),
                    (e, ctx) -> "Visit number is required on " + e.eventType() + " but is missing"),

            fixed("REQ-09", Severity.REJECT,
                    (e, ctx) -> !KnownEventTypes.PATIENT_ADMITTED.equals(e.eventType()) || isValidAdmit(e),
                    (e, ctx) -> "PatientAdmitted requires class, location and admitAt"),

            fixed("REQ-10", Severity.REJECT,
                    (e, ctx) -> !KnownEventTypes.PATIENT_DISCHARGED.equals(e.eventType())
                            || (e.body().encounter() != null && e.body().encounter().dischargeAt() != null),
                    (e, ctx) -> "PatientDischarged requires dischargeAt"),

            fixed("REQ-11", Severity.REJECT,
                    (e, ctx) -> !KnownEventTypes.PATIENTS_MERGED.equals(e.eventType()) || !isBlank(patient(e).priorMrn()),
                    (e, ctx) -> "PatientsMerged requires priorMrn"),

            fixed("REQ-12", Severity.REJECT,
                    (e, ctx) -> e.body().charges().stream().allMatch(ReqRules::isValidCharge),
                    (e, ctx) -> "Every charge requires code, quantity, amount and serviceDate"));

    private static Patient patient(CanonicalEvent event) {
        Patient patient = event.body().patient();
        return patient != null ? patient : BLANK_PATIENT;
    }

    private static String visitNumber(CanonicalEvent event) {
        Encounter encounter = event.body().encounter();
        return encounter == null ? null : encounter.visitNumber();
    }

    private static boolean isValidAdmit(CanonicalEvent event) {
        Encounter encounter = event.body().encounter();
        return encounter != null
                && !isBlank(encounter.patientClass())
                && !isBlank(encounter.pointOfCare())
                && encounter.admitAt() != null;
    }

    private static boolean isValidCharge(Charge charge) {
        return !isBlank(charge.code()) && charge.quantity() != null && charge.amount() != null
                && charge.serviceDate() != null;
    }

    private static final Patient BLANK_PATIENT = new Patient(null, null, null, null, null, null, null, null, null,
            null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
            null, null, null, null, null);

    private ReqRules() {
    }
}
