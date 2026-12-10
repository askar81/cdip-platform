package com.cdip.consumer.persistence;

import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** PR1 procedure; {@code codeType} classifies the code as CPT, HCPCS, ICD10PCS, ... */
@Entity
@Table(name = "cdip_procedure")
@Getter
@Setter
@NoArgsConstructor
public class CdipProcedure extends StagingChildEntity {

    private String code;
    private String description;
    private String codingSystem;
    private String codeType;
    private String modifiers;
    private LocalDateTime performedAt;
    private Integer minutes;
    private String surgeonId;
    private String surgeonName;
    private String associatedDiagnosisCode;
    private Integer priority;
}
