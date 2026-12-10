-- Section 10: cdip_staging_record must record which adapter produced the event now that every
-- format shares one staging table, not just HL7 v2.
ALTER TABLE cdip_staging_record
    ADD COLUMN source_format TEXT NOT NULL DEFAULT 'HL7V2';

ALTER TABLE cdip_staging_record
    ADD CONSTRAINT ck_cdip_staging_record_source_format
    CHECK (source_format IN ('HL7V2', 'FHIR', 'CCDA', 'CSV', 'XLSX', 'FIXED'));

ALTER TABLE cdip_staging_record ALTER COLUMN source_format DROP DEFAULT;

CREATE INDEX ix_cdip_staging_record_source_format ON cdip_staging_record (source_format);

COMMENT ON COLUMN cdip_staging_record.source_format IS 'Format the originating canonical event''s source.format carried: HL7V2 | FHIR | CCDA | CSV | XLSX | FIXED.';
