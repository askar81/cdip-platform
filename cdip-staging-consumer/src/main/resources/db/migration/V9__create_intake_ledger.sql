-- Section 7: one row per record dropped or flagged at any stage, no PHI. Passed counts are kept
-- in memory/metrics (Micrometer counters), not as a ledger row per success -- otherwise this
-- table would grow at the same rate as the data itself for no benefit.

CREATE TABLE intake_ledger (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    tracking_id TEXT,
    file_id     TEXT,
    stage       TEXT NOT NULL,   -- Received | FeedMatch | Parsed | Validated | Published | Consumed | Staged
    outcome     TEXT NOT NULL,   -- PASSED | DROPPED | FLAGGED
    reason_code TEXT,            -- e.g. FEED_UNKNOWN, CONTENT_MISMATCH, REPLAY, DUPLICATE_SOURCE, POSSIBLE_DUPLICATE
    rule_id     TEXT,            -- STR-xx / REQ-xx / FMT-xx / BUS-xx when the ledger entry came from a validation rule
    severity    TEXT,            -- REJECT | WARN, mirrors the rule's severity
    tenant_id   TEXT,
    facility_id TEXT,
    feed_id     TEXT,
    at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_intake_ledger_outcome CHECK (outcome IN ('PASSED', 'DROPPED', 'FLAGGED'))
);

-- Dashboard panels: counts per stage/reason, and per tenant/facility/feed drill-down.
CREATE INDEX ix_intake_ledger_stage_outcome ON intake_ledger (stage, outcome, at);
CREATE INDEX ix_intake_ledger_reason ON intake_ledger (reason_code, at);
CREATE INDEX ix_intake_ledger_tenant_facility_feed ON intake_ledger (tenant_id, facility_id, feed_id, at);
CREATE INDEX ix_intake_ledger_tracking_id ON intake_ledger (tracking_id);

COMMENT ON TABLE intake_ledger IS 'No-PHI audit trail: one row per record dropped or flagged at any pipeline stage (section 7). records_in = passed + dropped at every stage; passed counts are exposed as metrics, not ledger rows.';
