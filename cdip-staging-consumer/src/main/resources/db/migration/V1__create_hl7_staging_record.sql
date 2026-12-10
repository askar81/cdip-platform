CREATE TABLE hl7_staging_record (
    id                 UUID         PRIMARY KEY,
    tracking_id        VARCHAR(64)  NOT NULL,
    mrn                VARCHAR(64)  NOT NULL,
    patient_name       VARCHAR(256),
    date_of_birth      DATE,
    event_type         VARCHAR(16)  NOT NULL,
    trigger_event      VARCHAR(16),
    message_control_id VARCHAR(64),
    source_file        VARCHAR(512),
    kafka_partition    INTEGER,
    kafka_offset       BIGINT,
    raw_hl7_content    TEXT         NOT NULL,
    processed_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_hl7_staging_record_tracking_id UNIQUE (tracking_id)
);

-- Downstream jobs pick up work by patient and by arrival window.
CREATE INDEX ix_hl7_staging_record_mrn          ON hl7_staging_record (mrn);
CREATE INDEX ix_hl7_staging_record_processed_at ON hl7_staging_record (processed_at);

COMMENT ON TABLE  hl7_staging_record                 IS 'Single-patient HL7 v2 events staged from Kafka topic hl7-patient-events';
COMMENT ON COLUMN hl7_staging_record.tracking_id     IS 'Deterministic event ID from the hl7-tracking-id Kafka header; idempotency key';
COMMENT ON COLUMN hl7_staging_record.raw_hl7_content IS 'ER7-encoded message exactly as consumed (CR segment terminators)';
