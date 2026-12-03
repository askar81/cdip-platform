# Hl7FileProcess

A high-throughput HL7 v2 pipeline. It splits multi-patient batch files into single-patient messages, publishes each one to Kafka, and stages them in PostgreSQL.

```
 inbound/*.hl7                                                                   PostgreSQL
 ┌────────────┐   ┌───────────────────────────┐   hl7-patient-events   ┌───────────────────────────┐   ┌──────────────────────┐
 │ FHS/BHS    │──▶│ hl7-splitter-producer     │──(12 partitions,──────▶│ hl7-staging-consumer      │──▶│ hl7_staging_record   │
 │  MSH...    │   │  split (HAPI) → publish   │  key=sha256(MRN))      │  batch @KafkaListener × N │   │  (Flyway-managed)    │
 │  MSH...    │   └──────────┬────────────────┘                        └──────────┬────────────────┘   └──────────────────────┘
 │ BTS/FTS    │              │ malformed                                          │ poison
 └────────────┘              ▼                                                    ▼
                  error/<file>.errors.log                               hl7-patient-events.DLT
                  error/<file>.rejected.hl7
```

## Stack

Spring Boot 3.5 · Java 21 · Apache Kafka · HAPI HL7 v2 2.5.1 · Spring Data JPA / Hibernate 6 · PostgreSQL 16 · Flyway

## File Architecture

```
Hl7Processor/
├── pom.xml                                   # parent/aggregator (spring-boot-starter-parent 3.5.x)
├── docker-compose.yml                        # local Kafka (KRaft) + PostgreSQL
├── samples/adt_batch_20260929.hl7            # demo batch: A08s, a 2-patient A40, one corrupt message
│
├── hl7-common/                               # plain jar, no Spring
│   └── src/main/java/com/hl7parser/fileprocess/common/
│       ├── Hl7KafkaHeaders.java              # header-name contract between producer and consumer
│       ├── Hl7Contexts.java                  # HAPI context: canonical v2.5.1 model, no field validation
│       └── PatientIdentifiers.java           # PID-3 MRN resolution (prefers identifier type MR)
│
├── hl7-splitter-producer/                    # Component 1
│   └── src/main/java/com/hl7parser/fileprocess/producer/
│       ├── Hl7SplitterProducerApplication.java
│       ├── config/
│       │   ├── Hl7ProducerProperties.java    # typed hl7.* settings
│       │   ├── HapiConfig.java
│       │   └── KafkaTopicConfig.java         # provisions hl7-patient-events
│       ├── split/
│       │   ├── Hl7BatchSplitter.java         # streaming batch + patient-group splitter
│       │   ├── Hl7PatientMessage.java
│       │   ├── RejectedHl7Message.java
│       │   └── SplitSummary.java
│       ├── publish/
│       │   └── Hl7KafkaPublisher.java        # ProducerRecord + tracking headers
│       └── ingest/
│           ├── Hl7FileIngestionService.java  # inbound → processing → archive | error
│           ├── RejectedMessageQuarantine.java# file-based error log for malformed HL7
│           └── Hl7PublishException.java
│
└── hl7-staging-consumer/                     # Components 2 & 3
    ├── src/main/java/com/hl7parser/fileprocess/consumer/
    │   ├── Hl7StagingConsumerApplication.java
    │   ├── config/
    │   │   ├── Hl7ConsumerProperties.java
    │   │   ├── HapiConfig.java
    │   │   └── KafkaConsumerConfig.java      # concurrent batch container, retry back-off, DLT
    │   ├── listener/
    │   │   └── Hl7PatientEventListener.java  # @KafkaListener
    │   ├── extract/
    │   │   ├── Hl7MetadataExtractor.java     # HAPI parse + Terser paths
    │   │   ├── Hl7PatientMetadata.java
    │   │   └── Hl7ExtractionException.java
    │   ├── service/
    │   │   └── Hl7StagingService.java        # idempotent transactional batch insert
    │   └── persistence/
    │       ├── Hl7StagingRecord.java         # JPA entity
    │       └── Hl7StagingRecordRepository.java
    └── src/main/resources/
        ├── application.yml
        └── db/migration/V1__create_hl7_staging_record.sql
```

### How the packages are organised

Each application is split into packages by **stage of processing**, not by technical layer:

| Package | Responsibility | May depend on |
|---|---|---|
| `config` | Spring wiring and typed properties only, with no business logic | everything |
| `split` / `extract` | Pure HL7 logic built on HAPI and unit-testable without Spring, Kafka or a DB | `common` |
| `publish` / `listener` | Kafka edge: serialization, headers, error routing | `split` / `extract`, `service` |
| `ingest` | Filesystem edge: polling, claiming, archiving, quarantine | `split`, `publish` |
| `service` | Transaction boundaries | `persistence` |
| `persistence` | Entity and repository | — |

`hl7-common` holds only what both services must agree on: header names, the HAPI configuration, and the MRN rule. It must not depend on Spring.

## Key design decisions

| Concern | Decision |
|---|---|
| **Splitting** | Envelope segments (FHS/BHS/BTS/FTS) are stripped and the stream is cut at each MSH. A message with several PID groups (such as an ADT^A40 with repeating PATIENT groups) is fanned out: each derived message keeps the shared header segments (MSH, EVN) plus one PID group, and HAPI's Terser sets its MSH-10 to `<original>-n`. Single-patient messages are published byte-for-byte unchanged. |
| **Malformed input** | A structural pre-check (segment IDs, field separators, truncated MSH) runs first, then a full HAPI parse. Failures go to `error/<file>.errors.log` and `error/<file>.rejected.hl7`. The loop continues and one bad message never fails the file. A BTS-1 count mismatch is logged as a warning. |
| **Traceability** | Each event carries a `hl7-tracking-id` header, a UUID derived from (file, message #, patient #, payload). It shows up in both applications' logs (via MDC) and in `tracking_id` in the staging table. |
| **Delivery guarantees** | Producer: `acks=all` with idempotence; a file is archived only after every send is acknowledged. Consumer: offsets are committed after the DB transaction. Together this gives at-least-once delivery. Tracking IDs are deterministic and the consumer deduplicates on them, so the effective result is exactly-once staging. You can safely re-drop a file. |
| **Ordering** | The Kafka key is `sha256(MRN)`, so all events for one patient go to one partition in order. Hashing keeps raw MRNs out of broker logs and tooling. |
| **Throughput** | Producer: async sends, `linger.ms=20`, 64 KB batches, lz4 compression. Consumer: batch listener with 500 records per poll. Each poll is one transaction, with UUIDs generated in the app so Hibernate can JDBC-batch, and `reWriteBatchedInserts=true` so the driver sends multi-row INSERTs. You scale out by adding instances or raising `concurrency`, up to the partition count. |
| **Failure isolation** | Poison records (unparseable, or no MRN) go straight to `hl7-patient-events.DLT`. Transient failures (DB down) retry the batch with exponential back-off (8 retries, capped at 30 s). After that, the batch is sent to the DLT. |
| **PHI hygiene** | The application logs record tracking IDs, control IDs and positions only. Raw HL7 is written only to the error directory and the database. `Hl7StagingRecord.toString()` leaves out PHI. |
| **Version tolerance** | Every HL7 version is parsed into canonical v2.5.1 structures, so a single set of Terser paths covers 2.3, 2.4 and 2.5.x feeds. |

## Running locally

Prerequisites: JDK 21+ and Docker. Maven comes from the wrapper.

```bash
# 1. Infrastructure
docker compose up -d

# 2. Build and run the tests
./mvnw clean verify            # Windows: mvnw.cmd clean verify

# 3. Start the consumer (Flyway creates the table on first start)
./mvnw -pl hl7-staging-consumer spring-boot:run

# 4. Start the producer (in a second terminal)
./mvnw -pl hl7-splitter-producer spring-boot:run

# 5. Drop the sample batch into the inbound folder
cp samples/adt_batch_20260929.hl7 D:/HL7/incoming/
```

Expected result: 4 rows in `hl7_staging_record` (MSG00001, MSG00002, MSG00003-1, MSG00003-2). MSG00004 is rejected because of its corrupt line, so you will also get `D:\HL7\incoming\error\adt_batch_20260929.hl7.errors.log`, and the source file moves to `D:\HL7\incoming\archive\`.

### Clinical data model

Each staged event (`hl7_staging_record`) has child tables. All of them are deleted with the event (`ON DELETE CASCADE`).

| Table | From | Contents |
|---|---|---|
| `hl7_patient` | PID, MRG | Demographics, address, phones, email, race/ethnicity, language, marital status, SSN (last 4 only), prior MRN |
| `hl7_patient_contact` | NK1 | Next of kin and emergency contacts |
| `hl7_visit` | PV1, PV2 | Class, location, doctors, visit number, admit/discharge times, admit reason |
| `hl7_insurance` | IN1 | Plan, payer, group, policy number, member ID, insured person, coverage dates |
| `hl7_guarantor` | GT1 | Financially responsible party |
| `hl7_diagnosis` | DG1 | ICD code, description, type (admitting/working/final), priority |
| `hl7_procedure` | PR1 | Procedure code, `code_type` (CPT / HCPCS / ICD10PCS / ...), modifiers, surgeon |
| `hl7_charge` | FT1 | Charges: CPT/HCPCS code (FT1-25, or FT1-7 when that holds the code), modifiers, amounts, diagnoses |
| `hl7_allergy` | AL1 | Allergen, severity, reactions |
| `hl7_observation` | OBX | Vitals and results |
| `v_hl7_cpt_code` (view) | PR1 + FT1 | Every CPT/HCPCS code with patient, message type, amount and diagnoses |

`samples/full_clinical_batch.hl7` exercises every table: an ADT^A04, a DFT^P03 with three charges, and a sparse ADT^A08.

```sql
-- Everything about one patient's events
SELECT s.message_control_id, s.event_type, s.trigger_event, v.patient_class, v.attending_doctor_name, v.admit_at
FROM hl7_staging_record s LEFT JOIN hl7_visit v ON v.staging_record_id = s.id
WHERE s.mrn = 'MRN200001' ORDER BY s.processed_at;

-- Billed CPT/HCPCS codes
SELECT mrn, cpt_code, code_type, description, modifiers, amount, diagnosis_codes FROM v_hl7_cpt_code;

-- Active coverage per patient
SELECT p.mrn, i.set_id, i.company_name, i.policy_number, i.member_id, i.effective_date, i.expiration_date
FROM hl7_insurance i JOIN hl7_patient p ON p.staging_record_id = i.staging_record_id;
```

### Folders and logs

| Path | Purpose | Override with |
|---|---|---|
| `D:\HL7\incoming` | Drop batch files here | `HL7_INBOUND_DIR` |
| `D:\HL7\incoming\processing` | Files currently being processed | follows `HL7_INBOUND_DIR` |
| `D:\HL7\incoming\archive` | Fully published files | follows `HL7_INBOUND_DIR` |
| `D:\HL7\incoming\error` | Failed files, `*.errors.log`, `*.rejected.hl7` | follows `HL7_INBOUND_DIR` |
| `D:\HL7\logs` | `hl7-splitter-producer.log`, `hl7-staging-consumer.log` (roll at 10 MB, kept 7 days) | `HL7_LOG_DIR` |

The producer creates the folders under `incoming` on startup if they don't exist.

```sql
SELECT tracking_id, mrn, patient_name, date_of_birth, event_type, trigger_event, message_control_id, processed_at
FROM hl7_staging_record ORDER BY processed_at;
```

### Operational notes

- **Upstream contract.** Write files under a temporary name, then rename them to `*.hl7`. `min-file-age` is a second safeguard against picking up a file that is still being written.
- **Crash recovery.** On startup, any file left in `processing/` is moved back to `inbound/` and reprocessed. Duplicates are discarded by tracking ID.
- **Multiple producer instances** can share `inbound/`: an atomic move into `processing/` claims each file.
- **Configuration.** All connection settings can be overridden with environment variables: `KAFKA_BOOTSTRAP_SERVERS`, `HL7_DB_HOST`, `HL7_DB_PORT`, `HL7_DB_NAME`, `HL7_DB_USER`, `HL7_DB_PASSWORD`.
- **Production checklist.** Set topic replication factor to 3 with `min.insync.replicas=2`. Add TLS/SASL on Kafka. Use a secrets manager for the DB password. Encrypt the error and archive directories at rest. Add Actuator and Micrometer for lag and throughput metrics.

### Known limitations

- Patient-level splitting treats every segment after a PID, up to the next PID, as belonging to that patient. That fits ADT^A40/A39-style and most custom batch layouts. Message types that carry non-patient trailer segments after the last patient group need a structure-specific rule.
- For A40 merges, ordering is guaranteed per surviving MRN (PID-3), not across the prior MRN (MRG-1), because they hash to different partitions.
