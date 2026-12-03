-- MSH-3 / MSH-4 identify which client (facility) sent the event. Downstream systems match patients by
-- MRN *within* a client, so the sender must be queryable without parsing raw_hl7_content.
ALTER TABLE hl7_staging_record
    ADD COLUMN sending_application TEXT,
    ADD COLUMN sending_facility    TEXT;

-- Backfill rows staged before this migration: MSH-3 and MSH-4 are the 3rd and 4th '|'-separated values
-- of the first segment (MSH-1 is the separator itself).
UPDATE hl7_staging_record
   SET sending_application = NULLIF(split_part(raw_hl7_content, '|', 3), ''),
       sending_facility    = NULLIF(split_part(split_part(raw_hl7_content, '|', 4), '^', 1), '')
 WHERE sending_facility IS NULL
   AND raw_hl7_content LIKE 'MSH|%';

CREATE INDEX ix_hl7_staging_record_facility_mrn ON hl7_staging_record (sending_facility, mrn);
