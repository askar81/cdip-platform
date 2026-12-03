-- RCM client code for messages from a per-client inbound folder (incoming/DEMO/...), from the Kafka header
-- hl7-client-code. When present it decides the client instead of the sending facility (MSH-4).
ALTER TABLE hl7_staging_record ADD COLUMN client_code TEXT;
