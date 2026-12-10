-- Section 5: Layer 3 (FMT) and Layer 4 (BUS) rule severity is "configurable per tenant". Layer 1
-- (STR) and Layer 2 (REQ) severities are fixed by design and have no override row. Absent a row
-- here, each rule's default severity (RuleCatalog.DEFAULTS in cdip-producer) applies.
CREATE TABLE rule_severity_override (
    tenant_id  TEXT NOT NULL,
    rule_id    TEXT NOT NULL,   -- e.g. FMT-07, BUS-03
    severity   TEXT NOT NULL,   -- REJECT | WARN
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (tenant_id, rule_id),
    CONSTRAINT ck_rule_severity_override_severity CHECK (severity IN ('REJECT', 'WARN'))
);

COMMENT ON TABLE rule_severity_override IS 'Per-tenant severity override for a Layer 3/4 validation rule (section 5). Layer 1/2 rules have fixed severity and are never overridden here.';
