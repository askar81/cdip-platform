-- Clinical and financial detail extracted from each staged HL7 event.
-- Every table hangs off hl7_staging_record and is deleted with it. Rows are a snapshot of what one
-- message said: this is staging, not a patient master, so the same MRN legitimately appears many times.
-- Free-text and code columns are TEXT: senders routinely exceed the lengths in the HL7 spec, and PostgreSQL
-- stores TEXT and VARCHAR identically.

-- PID (+ MRG-1 prior MRN for merges) ------------------------------------------------------------
CREATE TABLE hl7_patient (
    id                 UUID PRIMARY KEY,
    staging_record_id  UUID NOT NULL UNIQUE REFERENCES hl7_staging_record (id) ON DELETE CASCADE,
    mrn                TEXT,
    account_number     TEXT,
    prior_mrn          TEXT,
    family_name        TEXT,
    given_name         TEXT,
    middle_name        TEXT,
    name_suffix        TEXT,
    name_prefix        TEXT,
    mother_maiden_name TEXT,
    date_of_birth      DATE,
    sex                TEXT,
    race_code          TEXT,
    race_text          TEXT,
    ethnicity_code     TEXT,
    ethnicity_text     TEXT,
    marital_status     TEXT,
    primary_language   TEXT,
    religion           TEXT,
    address_line1      TEXT,
    address_line2      TEXT,
    city               TEXT,
    state              TEXT,
    postal_code        TEXT,
    country            TEXT,
    county             TEXT,
    home_phone         TEXT,
    business_phone     TEXT,
    email              TEXT,
    ssn_last4          TEXT,
    death_at           TIMESTAMP,
    death_indicator    TEXT
);
CREATE INDEX ix_hl7_patient_mrn ON hl7_patient (mrn);
CREATE INDEX ix_hl7_patient_name_dob ON hl7_patient (family_name, given_name, date_of_birth);

-- NK1 -------------------------------------------------------------------------------------------
CREATE TABLE hl7_patient_contact (
    id                 UUID PRIMARY KEY,
    staging_record_id  UUID NOT NULL REFERENCES hl7_staging_record (id) ON DELETE CASCADE,
    set_id             INTEGER,
    name               TEXT,
    relationship_code  TEXT,
    relationship_text  TEXT,
    contact_role       TEXT,
    address_line1      TEXT,
    address_line2      TEXT,
    city               TEXT,
    state              TEXT,
    postal_code        TEXT,
    country            TEXT,
    home_phone         TEXT,
    business_phone     TEXT,
    email              TEXT
);
CREATE INDEX ix_hl7_patient_contact_record ON hl7_patient_contact (staging_record_id);

-- PV1 + PV2 -------------------------------------------------------------------------------------
CREATE TABLE hl7_visit (
    id                     UUID PRIMARY KEY,
    staging_record_id      UUID NOT NULL UNIQUE REFERENCES hl7_staging_record (id) ON DELETE CASCADE,
    visit_number           TEXT,
    patient_class          TEXT,
    admission_type         TEXT,
    point_of_care          TEXT,
    room                   TEXT,
    bed                    TEXT,
    facility               TEXT,
    hospital_service       TEXT,
    admit_source           TEXT,
    patient_type           TEXT,
    financial_class        TEXT,
    attending_doctor_id    TEXT,
    attending_doctor_name  TEXT,
    referring_doctor_id    TEXT,
    referring_doctor_name  TEXT,
    admitting_doctor_id    TEXT,
    admitting_doctor_name  TEXT,
    discharge_disposition  TEXT,
    admit_at               TIMESTAMP,
    discharge_at           TIMESTAMP,
    admit_reason           TEXT
);
CREATE INDEX ix_hl7_visit_visit_number ON hl7_visit (visit_number);

-- IN1 -------------------------------------------------------------------------------------------
CREATE TABLE hl7_insurance (
    id                         UUID PRIMARY KEY,
    staging_record_id          UUID NOT NULL REFERENCES hl7_staging_record (id) ON DELETE CASCADE,
    set_id                     INTEGER,
    plan_id                    TEXT,
    plan_name                  TEXT,
    plan_type                  TEXT,
    company_id                 TEXT,
    company_name               TEXT,
    company_address_line1      TEXT,
    company_city               TEXT,
    company_state              TEXT,
    company_postal_code        TEXT,
    company_phone              TEXT,
    group_number               TEXT,
    group_name                 TEXT,
    policy_number              TEXT,
    member_id                  TEXT,
    insured_name               TEXT,
    insured_relationship_code  TEXT,
    insured_relationship_text  TEXT,
    insured_date_of_birth      DATE,
    effective_date             DATE,
    expiration_date            DATE,
    coordination_priority      TEXT
);
CREATE INDEX ix_hl7_insurance_record ON hl7_insurance (staging_record_id);

-- GT1 -------------------------------------------------------------------------------------------
CREATE TABLE hl7_guarantor (
    id                 UUID PRIMARY KEY,
    staging_record_id  UUID NOT NULL REFERENCES hl7_staging_record (id) ON DELETE CASCADE,
    set_id             INTEGER,
    guarantor_number   TEXT,
    name               TEXT,
    guarantor_type     TEXT,
    relationship_code  TEXT,
    relationship_text  TEXT,
    date_of_birth      DATE,
    sex                TEXT,
    address_line1      TEXT,
    city               TEXT,
    state              TEXT,
    postal_code        TEXT,
    home_phone         TEXT,
    business_phone     TEXT
);
CREATE INDEX ix_hl7_guarantor_record ON hl7_guarantor (staging_record_id);

-- DG1 -------------------------------------------------------------------------------------------
CREATE TABLE hl7_diagnosis (
    id                 UUID PRIMARY KEY,
    staging_record_id  UUID NOT NULL REFERENCES hl7_staging_record (id) ON DELETE CASCADE,
    set_id             INTEGER,
    code               TEXT,
    description        TEXT,
    coding_system      TEXT,
    diagnosis_type     TEXT,
    priority           INTEGER,
    diagnosed_at       TIMESTAMP,
    clinician_name     TEXT
);
CREATE INDEX ix_hl7_diagnosis_record ON hl7_diagnosis (staging_record_id);
CREATE INDEX ix_hl7_diagnosis_code ON hl7_diagnosis (code);

-- PR1 -------------------------------------------------------------------------------------------
CREATE TABLE hl7_procedure (
    id                         UUID PRIMARY KEY,
    staging_record_id          UUID NOT NULL REFERENCES hl7_staging_record (id) ON DELETE CASCADE,
    set_id                     INTEGER,
    code                       TEXT,
    description                TEXT,
    coding_system              TEXT,
    code_type                  TEXT,   -- CPT | HCPCS | ICD10PCS | ICD9CM | OTHER | UNKNOWN
    modifiers                  TEXT,   -- comma-separated
    performed_at               TIMESTAMP,
    minutes                    INTEGER,
    surgeon_id                 TEXT,
    surgeon_name               TEXT,
    associated_diagnosis_code  TEXT,
    priority                   INTEGER
);
CREATE INDEX ix_hl7_procedure_record ON hl7_procedure (staging_record_id);
CREATE INDEX ix_hl7_procedure_code ON hl7_procedure (code);

-- FT1 (DFT^P03 charges) -------------------------------------------------------------------------
CREATE TABLE hl7_charge (
    id                       UUID PRIMARY KEY,
    staging_record_id        UUID NOT NULL REFERENCES hl7_staging_record (id) ON DELETE CASCADE,
    set_id                   INTEGER,
    transaction_id           TEXT,
    transaction_type         TEXT,   -- CG charge | CD credit | PY payment | AJ adjustment
    transaction_date         TIMESTAMP,
    posting_date             TIMESTAMP,
    transaction_code         TEXT,
    transaction_description  TEXT,
    procedure_code           TEXT,   -- FT1-25, or FT1-7 when that is a CPT/HCPCS code
    procedure_description    TEXT,
    procedure_code_type      TEXT,
    procedure_modifiers      TEXT,   -- comma-separated
    quantity                 NUMERIC(12, 3),
    amount                   NUMERIC(14, 2),
    unit_amount              NUMERIC(14, 2),
    department_code          TEXT,
    diagnosis_codes          TEXT,   -- comma-separated FT1-19
    performed_by             TEXT,
    ordered_by               TEXT
);
CREATE INDEX ix_hl7_charge_record ON hl7_charge (staging_record_id);
CREATE INDEX ix_hl7_charge_procedure_code ON hl7_charge (procedure_code);

-- AL1 -------------------------------------------------------------------------------------------
CREATE TABLE hl7_allergy (
    id                 UUID PRIMARY KEY,
    staging_record_id  UUID NOT NULL REFERENCES hl7_staging_record (id) ON DELETE CASCADE,
    set_id             INTEGER,
    allergen_type      TEXT,
    allergen_code      TEXT,
    allergen_text      TEXT,
    severity           TEXT,
    reactions          TEXT,   -- comma-separated
    identified_date    DATE
);
CREATE INDEX ix_hl7_allergy_record ON hl7_allergy (staging_record_id);

-- OBX -------------------------------------------------------------------------------------------
CREATE TABLE hl7_observation (
    id                 UUID PRIMARY KEY,
    staging_record_id  UUID NOT NULL REFERENCES hl7_staging_record (id) ON DELETE CASCADE,
    set_id             INTEGER,
    value_type         TEXT,
    observation_code   TEXT,
    observation_text   TEXT,
    coding_system      TEXT,
    observation_value  TEXT,
    units              TEXT,
    reference_range    TEXT,
    abnormal_flags     TEXT,
    result_status      TEXT,
    observed_at        TIMESTAMP
);
CREATE INDEX ix_hl7_observation_record ON hl7_observation (staging_record_id);

-- Every CPT/HCPCS code seen, from both procedure (PR1) and charge (FT1) segments --------------------
CREATE VIEW v_hl7_cpt_code AS
SELECT s.id                 AS staging_record_id,
       s.mrn,
       s.event_type || '^' || s.trigger_event AS message_type,
       s.message_control_id,
       'PR1'                AS source_segment,
       p.code               AS cpt_code,
       p.code_type,
       p.description,
       p.modifiers,
       p.performed_at       AS service_at,
       NULL::NUMERIC(14, 2) AS amount,
       p.associated_diagnosis_code AS diagnosis_codes,
       s.processed_at
FROM hl7_procedure p
JOIN hl7_staging_record s ON s.id = p.staging_record_id
WHERE p.code_type IN ('CPT', 'HCPCS')
UNION ALL
SELECT s.id,
       s.mrn,
       s.event_type || '^' || s.trigger_event,
       s.message_control_id,
       'FT1',
       c.procedure_code,
       c.procedure_code_type,
       c.procedure_description,
       c.procedure_modifiers,
       c.transaction_date,
       c.amount,
       c.diagnosis_codes,
       s.processed_at
FROM hl7_charge c
JOIN hl7_staging_record s ON s.id = c.staging_record_id
WHERE c.procedure_code_type IN ('CPT', 'HCPCS');
