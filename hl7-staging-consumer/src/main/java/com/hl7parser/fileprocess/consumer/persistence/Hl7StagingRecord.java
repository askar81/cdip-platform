package com.hl7parser.fileprocess.consumer.persistence;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

/**
 * One single-patient HL7 event staged for downstream processing.
 * <p>
 * The id is generated in the application ({@link GenerationType#UUID}) instead of by the database,
 * so Hibernate can JDBC-batch inserts (IDENTITY columns disable batching). {@code tracking_id} has a
 * unique constraint and makes ingestion idempotent across Kafka redeliveries and file replays.
 * Schema is owned by Flyway: {@code db/migration/V1__create_hl7_staging_record.sql}.
 */
@Entity
@Table(name = "hl7_staging_record")
public class Hl7StagingRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tracking_id", nullable = false, updatable = false, length = 64)
    private String trackingId;

    @Column(name = "mrn", nullable = false, length = 64)
    private String mrn;

    @Column(name = "patient_name", length = 256)
    private String patientName;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Column(name = "event_type", nullable = false, length = 16)
    private String eventType;

    @Column(name = "trigger_event", length = 16)
    private String triggerEvent;

    @Column(name = "message_control_id", length = 64)
    private String messageControlId;

    @Column(name = "source_file", length = 512)
    private String sourceFile;

    @Column(name = "kafka_partition")
    private Integer kafkaPartition;

    @Column(name = "kafka_offset")
    private Long kafkaOffset;

    @Column(name = "raw_hl7_content", nullable = false, columnDefinition = "text")
    private String rawHl7Content;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    /** MSH-3: sending application. */
    @Column(name = "sending_application")
    private String sendingApplication;

    /** MSH-4: sending facility; MRNs are unique only within it. */
    @Column(name = "sending_facility")
    private String sendingFacility;

    /** RCM client code of the per-client inbound folder the file came from, or null. */
    @Column(name = "client_code")
    private String clientCode;

    // Clinical detail. Cascade means saving the staging record inserts everything in one transaction/batch.

    @OneToOne(mappedBy = "stagingRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private Hl7Patient patient;

    @OneToOne(mappedBy = "stagingRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private Hl7Visit visit;

    @OneToMany(mappedBy = "stagingRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Hl7PatientContact> contacts = new ArrayList<>();

    @OneToMany(mappedBy = "stagingRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Hl7Insurance> insurances = new ArrayList<>();

    @OneToMany(mappedBy = "stagingRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Hl7Guarantor> guarantors = new ArrayList<>();

    @OneToMany(mappedBy = "stagingRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Hl7Diagnosis> diagnoses = new ArrayList<>();

    @OneToMany(mappedBy = "stagingRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Hl7Procedure> procedures = new ArrayList<>();

    @OneToMany(mappedBy = "stagingRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Hl7Charge> charges = new ArrayList<>();

    @OneToMany(mappedBy = "stagingRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Hl7Allergy> allergies = new ArrayList<>();

    @OneToMany(mappedBy = "stagingRecord", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Hl7Observation> observations = new ArrayList<>();

    protected Hl7StagingRecord() {
        // for JPA
    }

    public Hl7StagingRecord(String trackingId,
                            String mrn,
                            String patientName,
                            LocalDate dateOfBirth,
                            String eventType,
                            String triggerEvent,
                            String messageControlId,
                            String sourceFile,
                            Integer kafkaPartition,
                            Long kafkaOffset,
                            String rawHl7Content,
                            Instant processedAt) {
        this.trackingId = trackingId;
        this.mrn = mrn;
        this.patientName = patientName;
        this.dateOfBirth = dateOfBirth;
        this.eventType = eventType;
        this.triggerEvent = triggerEvent;
        this.messageControlId = messageControlId;
        this.sourceFile = sourceFile;
        this.kafkaPartition = kafkaPartition;
        this.kafkaOffset = kafkaOffset;
        this.rawHl7Content = rawHl7Content;
        this.processedAt = processedAt;
    }

    public UUID getId() {
        return id;
    }

    public String getTrackingId() {
        return trackingId;
    }

    public String getMrn() {
        return mrn;
    }

    public String getPatientName() {
        return patientName;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public String getEventType() {
        return eventType;
    }

    public String getTriggerEvent() {
        return triggerEvent;
    }

    public String getMessageControlId() {
        return messageControlId;
    }

    public String getSourceFile() {
        return sourceFile;
    }

    public Integer getKafkaPartition() {
        return kafkaPartition;
    }

    public Long getKafkaOffset() {
        return kafkaOffset;
    }

    public String getRawHl7Content() {
        return rawHl7Content;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }

    public String getSendingApplication() {
        return sendingApplication;
    }

    public String getSendingFacility() {
        return sendingFacility;
    }

    public String getClientCode() {
        return clientCode;
    }

    public void setClientCode(String clientCode) {
        this.clientCode = clientCode;
    }

    public void setSendingSystem(String sendingApplication, String sendingFacility) {
        this.sendingApplication = sendingApplication;
        this.sendingFacility = sendingFacility;
    }

    public Hl7Patient getPatient() {
        return patient;
    }

    public void attachPatient(Hl7Patient patient) {
        patient.setStagingRecord(this);
        this.patient = patient;
    }

    public Hl7Visit getVisit() {
        return visit;
    }

    public void attachVisit(Hl7Visit visit) {
        visit.setStagingRecord(this);
        this.visit = visit;
    }

    /** Links a repeating-segment row to this record and adds it to the matching collection. */
    public void addChild(StagingChildEntity child) {
        child.setStagingRecord(this);
        switch (child) {
            case Hl7PatientContact contact -> contacts.add(contact);
            case Hl7Insurance insurance -> insurances.add(insurance);
            case Hl7Guarantor guarantor -> guarantors.add(guarantor);
            case Hl7Diagnosis diagnosis -> diagnoses.add(diagnosis);
            case Hl7Procedure procedure -> procedures.add(procedure);
            case Hl7Charge charge -> charges.add(charge);
            case Hl7Allergy allergy -> allergies.add(allergy);
            case Hl7Observation observation -> observations.add(observation);
            default -> throw new IllegalArgumentException("Unsupported child entity " + child.getClass().getName());
        }
    }

    public List<Hl7PatientContact> getContacts() {
        return Collections.unmodifiableList(contacts);
    }

    public List<Hl7Insurance> getInsurances() {
        return Collections.unmodifiableList(insurances);
    }

    public List<Hl7Guarantor> getGuarantors() {
        return Collections.unmodifiableList(guarantors);
    }

    public List<Hl7Diagnosis> getDiagnoses() {
        return Collections.unmodifiableList(diagnoses);
    }

    public List<Hl7Procedure> getProcedures() {
        return Collections.unmodifiableList(procedures);
    }

    public List<Hl7Charge> getCharges() {
        return Collections.unmodifiableList(charges);
    }

    public List<Hl7Allergy> getAllergies() {
        return Collections.unmodifiableList(allergies);
    }

    public List<Hl7Observation> getObservations() {
        return Collections.unmodifiableList(observations);
    }

    @Override
    public String toString() {
        // Deliberately excludes PHI (MRN, name, DOB, raw payload).
        return "Hl7StagingRecord[id=" + id + ", trackingId=" + trackingId + ", eventType=" + eventType
                + "^" + triggerEvent + ", controlId=" + messageControlId + "]";
    }
}
