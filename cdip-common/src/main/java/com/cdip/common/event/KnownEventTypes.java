package com.cdip.common.event;

import java.util.List;

/**
 * The 12 event types the design calls out by name, each with a short description. This is
 * <b>not</b> the event type catalog itself (that is {@code event_type_catalog}, a configurable
 * database table loaded by both services) — it is the seed data for that table's Flyway
 * migration and the fallback list used if the catalog cannot be reached. Code must not switch on
 * these constants as if they were an exhaustive enum; new feeds can add event types the catalog
 * knows about but this class does not.
 */
public final class KnownEventTypes {

    public static final String PATIENT_REGISTERED = "PatientRegistered";
    public static final String PATIENT_ADMITTED = "PatientAdmitted";
    public static final String PATIENT_TRANSFERRED = "PatientTransferred";
    public static final String PATIENT_DISCHARGED = "PatientDischarged";
    public static final String PATIENT_UPDATED = "PatientUpdated";
    public static final String ADMIT_CANCELLED = "AdmitCancelled";
    public static final String DISCHARGE_CANCELLED = "DischargeCancelled";
    public static final String PATIENTS_MERGED = "PatientsMerged";
    public static final String CHARGES_POSTED = "ChargesPosted";
    public static final String APPOINTMENT_BOOKED = "AppointmentBooked";
    public static final String RESULT_REPORTED = "ResultReported";
    public static final String DOCUMENT_RECEIVED = "DocumentReceived";

    /** @param code event type code; @param description human-readable summary */
    public record Seed(String code, String description) {
    }

    public static final List<Seed> SEED = List.of(
            new Seed(PATIENT_REGISTERED, "New patient registered (ADT^A04/A28, FHIR Patient create, CSV census)"),
            new Seed(PATIENT_ADMITTED, "Patient admitted (ADT^A01, FHIR Encounter in-progress)"),
            new Seed(PATIENT_TRANSFERRED, "Patient transferred (ADT^A02, Encounter location change)"),
            new Seed(PATIENT_DISCHARGED, "Patient discharged (ADT^A03, Encounter finished, C-CDA discharge summary)"),
            new Seed(PATIENT_UPDATED, "Patient demographic update (ADT^A08/A31, Patient update)"),
            new Seed(ADMIT_CANCELLED, "Admit cancelled (ADT^A11, Encounter cancelled)"),
            new Seed(DISCHARGE_CANCELLED, "Discharge cancelled (ADT^A13, Encounter back to in-progress)"),
            new Seed(PATIENTS_MERGED, "Patients merged (ADT^A40/A39, Patient link)"),
            new Seed(CHARGES_POSTED, "Charges posted (DFT^P03, FHIR ChargeItem, charge file rows)"),
            new Seed(APPOINTMENT_BOOKED, "Appointment booked (SIU^S12, FHIR Appointment)"),
            new Seed(RESULT_REPORTED, "Result reported (ORU^R01, FHIR Observation/DiagnosticReport)"),
            new Seed(DOCUMENT_RECEIVED, "Document received (MDM^T02, FHIR DocumentReference, C-CDA documents)"));

    private KnownEventTypes() {
    }
}
