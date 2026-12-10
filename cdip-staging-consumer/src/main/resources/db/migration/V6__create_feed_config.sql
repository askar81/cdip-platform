-- Section 2: one feed registry for every inbound format, replacing the old client-folder /
-- sending-facility special cases. A file is routed by matching its path against path_pattern;
-- the most specific (longest) pattern among active feeds wins. feed_id is the business key other
-- tables (feed_field_mapping, intake_ledger, tenant_config overrides) hang off.

CREATE TABLE feed_config (
    id               UUID PRIMARY KEY,
    tenant_id        TEXT NOT NULL,
    facility_id      TEXT NOT NULL,
    feed_id          TEXT NOT NULL,
    path_pattern      TEXT NOT NULL,
    format           TEXT NOT NULL,   -- HL7V2 | FHIR | CCDA | CSV | XLSX | FIXED
    mapping_version  TEXT NOT NULL,
    event_type_mode  TEXT NOT NULL DEFAULT 'FIXED',  -- FIXED | COLUMN
    fixed_event_type TEXT,
    -- Resend dedup (section 7, check 2): skip a duplicate source record id outright, or stage it
    -- flagged. Per-feed because some feeds legitimately resend (e.g. corrected files).
    resend_policy    TEXT NOT NULL DEFAULT 'SKIP',   -- SKIP | STAGE_FLAGGED
    active           BOOLEAN NOT NULL DEFAULT false,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_feed_config_feed_id UNIQUE (feed_id),
    CONSTRAINT ck_feed_config_format CHECK (format IN ('HL7V2', 'FHIR', 'CCDA', 'CSV', 'XLSX', 'FIXED')),
    CONSTRAINT ck_feed_config_event_type_mode CHECK (event_type_mode IN ('FIXED', 'COLUMN')),
    CONSTRAINT ck_feed_config_resend_policy CHECK (resend_policy IN ('SKIP', 'STAGE_FLAGGED'))
);

-- Path matching scans active feeds in specificity order (pattern length desc); this index keeps
-- that cheap even with many feeds.
CREATE INDEX ix_feed_config_active ON feed_config (active);
CREATE INDEX ix_feed_config_tenant_facility ON feed_config (tenant_id, facility_id);

COMMENT ON TABLE feed_config IS 'One row per inbound feed: which path pattern it owns, its format and mapping version. A feed stays inactive until its mapping is reviewed and a test file has passed (section 2).';
COMMENT ON COLUMN feed_config.path_pattern IS 'Ant-style glob matched against the inbound file''s path relative to the inbound root, e.g. "ADT/**/*.hl7". Most specific active match wins; no match or a tie sends the whole file to error/ (FEED_UNKNOWN / FEED_AMBIGUOUS).';
COMMENT ON COLUMN feed_config.event_type_mode IS 'FIXED: every record from this feed is fixed_event_type. COLUMN: the event type is mapped from a source column via feed_field_mapping (canonical_path = ''eventType'').';

-- Section 3: drives CSV / Excel / fixed-width mapping entirely from data, so a new client layout
-- needs only new rows here, never new code.
CREATE TABLE feed_field_mapping (
    id               UUID PRIMARY KEY,
    feed_id          TEXT NOT NULL REFERENCES feed_config (feed_id) ON DELETE CASCADE,
    mapping_version  TEXT NOT NULL,
    canonical_path   TEXT NOT NULL,   -- dotted path into the canonical event, e.g. "patient.mrn", "charges[].code"
    source           TEXT NOT NULL,   -- column name, column letter (Excel), or "start-end" (fixed-width)
    transform        TEXT,            -- trim | date:<pattern> | code-map:<name> | decimal:<scale> | null
    default_value    TEXT,
    required         BOOLEAN NOT NULL DEFAULT false,
    sort_order       INTEGER NOT NULL DEFAULT 0,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX ix_feed_field_mapping_feed_version ON feed_field_mapping (feed_id, mapping_version);

COMMENT ON TABLE feed_field_mapping IS 'Field-by-field mapping for the data-driven adapters (CSV, Excel, fixed-width): one row per canonical field. HL7/FHIR/C-CDA adapters map in code and do not use this table (section 3).';
COMMENT ON COLUMN feed_field_mapping.source IS 'CSV: header column name. Excel: column letter (e.g. "C") within the mapped sheet. Fixed-width: "start-end", 1-based inclusive character positions.';
COMMENT ON COLUMN feed_field_mapping.transform IS 'Optional transform applied to the raw source value before it is placed on canonical_path: trim, date:<java.time pattern>, code-map:<lookup name>, decimal:<scale>.';
