package com.hl7parser.fileprocess.consumer.persistence;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** DG1 diagnosis (typically ICD-10-CM, coding system I10). */
@Entity
@Table(name = "hl7_diagnosis")
@Getter
@Setter
@NoArgsConstructor
public class Hl7Diagnosis extends StagingChildEntity {

    private String code;
    private String description;
    private String codingSystem;
    /** A admitting, W working, F final (HL7 table 0052). */
    private String diagnosisType;
    private Integer priority;
    private LocalDateTime diagnosedAt;
    private String clinicianName;
}
