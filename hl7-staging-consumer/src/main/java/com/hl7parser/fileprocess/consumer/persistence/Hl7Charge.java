package com.hl7parser.fileprocess.consumer.persistence;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** FT1 financial transaction (DFT^P03), carrying the billed CPT/HCPCS code. */
@Entity
@Table(name = "hl7_charge")
@Getter
@Setter
@NoArgsConstructor
public class Hl7Charge extends StagingChildEntity {

    private String transactionId;
    private String transactionType;
    private LocalDateTime transactionDate;
    private LocalDateTime postingDate;
    private String transactionCode;
    private String transactionDescription;
    private String procedureCode;
    private String procedureDescription;
    private String procedureCodeType;
    private String procedureModifiers;
    private BigDecimal quantity;
    private BigDecimal amount;
    private BigDecimal unitAmount;
    private String departmentCode;
    private String diagnosisCodes;
    private String performedBy;
    private String orderedBy;
}
