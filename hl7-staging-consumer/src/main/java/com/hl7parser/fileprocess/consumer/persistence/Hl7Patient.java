package com.hl7parser.fileprocess.consumer.persistence;

import java.time.LocalDate;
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

/** PID demographics as sent in one event (plus MRG-1 prior MRN on merges). */
@Entity
@Table(name = "hl7_patient")
@Getter
@Setter
@NoArgsConstructor
public class Hl7Patient {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staging_record_id", nullable = false, updatable = false)
    private Hl7StagingRecord stagingRecord;

    private String mrn;
    private String accountNumber;
    private String priorMrn;

    private String familyName;
    private String givenName;
    private String middleName;
    private String nameSuffix;
    private String namePrefix;
    private String motherMaidenName;

    private LocalDate dateOfBirth;
    private String sex;
    private String raceCode;
    private String raceText;
    private String ethnicityCode;
    private String ethnicityText;
    private String maritalStatus;
    private String primaryLanguage;
    private String religion;

    private String addressLine1;
    private String addressLine2;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    private String county;

    private String homePhone;
    private String businessPhone;
    private String email;

    /** Only the last four digits of PID-19 are kept; the full SSN is never needed for staging. */
    private String ssnLast4;

    private LocalDateTime deathAt;
    private String deathIndicator;
}
