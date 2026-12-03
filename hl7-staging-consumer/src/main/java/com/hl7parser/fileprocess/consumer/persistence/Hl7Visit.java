package com.hl7parser.fileprocess.consumer.persistence;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** PV1 encounter data, with the admit reason from PV2-3. */
@Entity
@Table(name = "hl7_visit")
@Getter
@Setter
@NoArgsConstructor
public class Hl7Visit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staging_record_id", nullable = false, updatable = false)
    private Hl7StagingRecord stagingRecord;

    private String visitNumber;
    private String patientClass;
    private String admissionType;
    private String pointOfCare;
    private String room;
    private String bed;
    private String facility;
    private String hospitalService;
    private String admitSource;
    private String patientType;
    private String financialClass;
    private String attendingDoctorId;
    private String attendingDoctorName;
    private String referringDoctorId;
    private String referringDoctorName;
    private String admittingDoctorId;
    private String admittingDoctorName;
    private String dischargeDisposition;
    private LocalDateTime admitAt;
    private LocalDateTime dischargeAt;
    private String admitReason;
}
