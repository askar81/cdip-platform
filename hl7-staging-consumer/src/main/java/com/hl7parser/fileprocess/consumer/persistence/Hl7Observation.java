package com.hl7parser.fileprocess.consumer.persistence;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** OBX observation (vitals on ADT, results on ORU). */
@Entity
@Table(name = "hl7_observation")
@Getter
@Setter
@NoArgsConstructor
public class Hl7Observation extends StagingChildEntity {

    private String valueType;
    private String observationCode;
    private String observationText;
    private String codingSystem;
    private String observationValue;
    private String units;
    private String referenceRange;
    private String abnormalFlags;
    private String resultStatus;
    private LocalDateTime observedAt;
}
