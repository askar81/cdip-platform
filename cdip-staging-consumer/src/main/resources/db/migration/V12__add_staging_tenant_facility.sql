-- The canonical envelope is explicitly multi-tenant (tenantId/facilityId on every event,
-- section 3) but cdip_staging_record predates that and only carries sending_facility/client_code
-- (both free-text, HL7-era concepts). Layer 4 business rules (section 5) need to look up staged
-- visits scoped by tenant and facility -- e.g. BUS-03 "transfer or discharge names a staged
-- visit" -- so the staging row needs the same tenantId/facilityId the envelope carries.
-- sending_facility and client_code are untouched; they keep whatever historical meaning they had.
ALTER TABLE cdip_staging_record
    ADD COLUMN tenant_id   TEXT,
    ADD COLUMN facility_id TEXT;

CREATE INDEX ix_cdip_staging_record_tenant_facility_mrn ON cdip_staging_record (tenant_id, facility_id, mrn);

COMMENT ON COLUMN cdip_staging_record.tenant_id IS 'From the canonical envelope (section 3). Null for rows staged before this migration.';
COMMENT ON COLUMN cdip_staging_record.facility_id IS 'From the canonical envelope (section 3). Null for rows staged before this migration.';
