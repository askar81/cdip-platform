-- Phase 1 CDIP rebrand: hl7_* tables and the v_hl7_cpt_code view become cdip_* / v_cdip_cpt_code.
-- Renamed in place (ALTER TABLE/INDEX/VIEW), so existing rows and FKs survive. V1-V4 are never edited.

ALTER TABLE hl7_staging_record RENAME TO cdip_staging_record;
ALTER TABLE hl7_patient         RENAME TO cdip_patient;
ALTER TABLE hl7_patient_contact RENAME TO cdip_patient_contact;
ALTER TABLE hl7_visit           RENAME TO cdip_visit;
ALTER TABLE hl7_insurance       RENAME TO cdip_insurance;
ALTER TABLE hl7_guarantor       RENAME TO cdip_guarantor;
ALTER TABLE hl7_diagnosis       RENAME TO cdip_diagnosis;
ALTER TABLE hl7_procedure       RENAME TO cdip_procedure;
ALTER TABLE hl7_charge          RENAME TO cdip_charge;
ALTER TABLE hl7_allergy         RENAME TO cdip_allergy;
ALTER TABLE hl7_observation     RENAME TO cdip_observation;

ALTER TABLE cdip_staging_record RENAME CONSTRAINT uq_hl7_staging_record_tracking_id TO uq_cdip_staging_record_tracking_id;

ALTER INDEX ix_hl7_staging_record_mrn          RENAME TO ix_cdip_staging_record_mrn;
ALTER INDEX ix_hl7_staging_record_processed_at RENAME TO ix_cdip_staging_record_processed_at;
ALTER INDEX ix_hl7_staging_record_facility_mrn RENAME TO ix_cdip_staging_record_facility_mrn;
ALTER INDEX ix_hl7_patient_mrn                 RENAME TO ix_cdip_patient_mrn;
ALTER INDEX ix_hl7_patient_name_dob            RENAME TO ix_cdip_patient_name_dob;
ALTER INDEX ix_hl7_patient_contact_record      RENAME TO ix_cdip_patient_contact_record;
ALTER INDEX ix_hl7_visit_visit_number          RENAME TO ix_cdip_visit_visit_number;
ALTER INDEX ix_hl7_insurance_record            RENAME TO ix_cdip_insurance_record;
ALTER INDEX ix_hl7_guarantor_record            RENAME TO ix_cdip_guarantor_record;
ALTER INDEX ix_hl7_diagnosis_record            RENAME TO ix_cdip_diagnosis_record;
ALTER INDEX ix_hl7_diagnosis_code              RENAME TO ix_cdip_diagnosis_code;
ALTER INDEX ix_hl7_procedure_record            RENAME TO ix_cdip_procedure_record;
ALTER INDEX ix_hl7_procedure_code              RENAME TO ix_cdip_procedure_code;
ALTER INDEX ix_hl7_charge_record               RENAME TO ix_cdip_charge_record;
ALTER INDEX ix_hl7_charge_procedure_code       RENAME TO ix_cdip_charge_procedure_code;
ALTER INDEX ix_hl7_allergy_record              RENAME TO ix_cdip_allergy_record;
ALTER INDEX ix_hl7_observation_record          RENAME TO ix_cdip_observation_record;

DROP VIEW v_hl7_cpt_code;

-- Every CPT/HCPCS code seen, from both procedure (PR1) and charge (FT1) segments -------------------
CREATE VIEW v_cdip_cpt_code AS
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
FROM cdip_procedure p
JOIN cdip_staging_record s ON s.id = p.staging_record_id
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
FROM cdip_charge c
JOIN cdip_staging_record s ON s.id = c.staging_record_id
WHERE c.procedure_code_type IN ('CPT', 'HCPCS');

COMMENT ON TABLE  cdip_staging_record                 IS 'Single-patient events staged from Kafka topic cdip-patient-events (HL7 v2 today; more source formats land in later phases)';
COMMENT ON COLUMN cdip_staging_record.tracking_id     IS 'Deterministic event ID from the cdip-tracking-id Kafka header; idempotency key';
COMMENT ON COLUMN cdip_staging_record.raw_hl7_content IS 'ER7-encoded message exactly as consumed (CR segment terminators)';
