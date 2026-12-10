-- Section 4: event types as configurable data, not a hard-coded enum. Seeded with the 12 types
-- the design calls out; a new feed can register event types beyond these without a code change.

CREATE TABLE event_type_catalog (
    code        TEXT PRIMARY KEY,
    description TEXT NOT NULL,
    active      BOOLEAN NOT NULL DEFAULT true,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);

COMMENT ON TABLE event_type_catalog IS 'Configurable event type catalog (section 4). Layer-2 rule REQ-02 rejects any event whose eventType is not an active row here.';

INSERT INTO event_type_catalog (code, description) VALUES
    ('PatientRegistered', 'New patient registered (ADT^A04/A28, FHIR Patient create, CSV census)'),
    ('PatientAdmitted', 'Patient admitted (ADT^A01, FHIR Encounter in-progress)'),
    ('PatientTransferred', 'Patient transferred (ADT^A02, Encounter location change)'),
    ('PatientDischarged', 'Patient discharged (ADT^A03, Encounter finished, C-CDA discharge summary)'),
    ('PatientUpdated', 'Patient demographic update (ADT^A08/A31, Patient update)'),
    ('AdmitCancelled', 'Admit cancelled (ADT^A11, Encounter cancelled)'),
    ('DischargeCancelled', 'Discharge cancelled (ADT^A13, Encounter back to in-progress)'),
    ('PatientsMerged', 'Patients merged (ADT^A40/A39, Patient link)'),
    ('ChargesPosted', 'Charges posted (DFT^P03, FHIR ChargeItem, charge file rows)'),
    ('AppointmentBooked', 'Appointment booked (SIU^S12, FHIR Appointment)'),
    ('ResultReported', 'Result reported (ORU^R01, FHIR Observation/DiagnosticReport)'),
    ('DocumentReceived', 'Document received (MDM^T02, FHIR DocumentReference, C-CDA documents)');
