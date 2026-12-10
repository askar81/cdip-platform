-- Section 8: per-tenant / per-client configuration. client_id = '*' holds the tenant defaults;
-- a specific client_id row overrides individual columns (nulls fall back to the '*' row, and if
-- that is also absent, to the hard-coded defaults in TenantConfigDefaults on both services).

CREATE TABLE tenant_config (
    tenant_id          TEXT NOT NULL,
    client_id          TEXT NOT NULL,
    tier               TEXT NOT NULL DEFAULT 'shared',  -- shared | dedicated
    topic_name         TEXT,
    partitions         INTEGER,
    consumer_group     TEXT,
    batch_size         INTEGER,
    consumer_threads   INTEGER,
    retry_budget_s     INTEGER,
    retry_first_wait_ms INTEGER,
    breaker_check_s    INTEGER,
    late_arrival_days  INTEGER,
    kms_key_id         TEXT,
    active             BOOLEAN NOT NULL DEFAULT true,
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_by         TEXT,
    PRIMARY KEY (tenant_id, client_id),
    CONSTRAINT ck_tenant_config_tier CHECK (tier IN ('shared', 'dedicated'))
);

COMMENT ON TABLE tenant_config IS 'Per-tenant defaults (client_id = ''*'') and per-client overrides (section 8). Both services cache this table and reload it on change; topic/partition changes are an operations step, not a live-reload setting.';

-- Section 8: every change is kept, who/what/when.
CREATE TABLE tenant_config_history (
    id          UUID PRIMARY KEY,
    tenant_id   TEXT NOT NULL,
    client_id   TEXT NOT NULL,
    changed_by  TEXT NOT NULL,
    changed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    change_note TEXT,
    -- Snapshot of the row's values after the change, so history reads do not need to replay diffs.
    snapshot    TEXT NOT NULL
);

CREATE INDEX ix_tenant_config_history_tenant_client ON tenant_config_history (tenant_id, client_id, changed_at);

COMMENT ON TABLE tenant_config_history IS 'Audit trail for tenant_config changes: who changed what row, when, and the resulting values (section 8).';

-- "Keep every change" means every change, including a direct SQL edit by an operator, not only
-- the ones that happen to go through application code (there is no admin API in this phase -
-- tenant_config is edited directly). A trigger is the one place that is guaranteed to see all of
-- them. SET cdip.changed_by = '<user>' in the session to attribute a change to a person; it falls
-- back to the database role.
CREATE OR REPLACE FUNCTION trg_tenant_config_history() RETURNS TRIGGER AS $$
BEGIN
    INSERT INTO tenant_config_history (id, tenant_id, client_id, changed_by, change_note, snapshot)
    VALUES (gen_random_uuid(), NEW.tenant_id, NEW.client_id,
            COALESCE(current_setting('cdip.changed_by', true), current_user),
            TG_OP, row_to_json(NEW)::text);
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER tenant_config_history_trigger
    AFTER INSERT OR UPDATE ON tenant_config
    FOR EACH ROW EXECUTE FUNCTION trg_tenant_config_history();
