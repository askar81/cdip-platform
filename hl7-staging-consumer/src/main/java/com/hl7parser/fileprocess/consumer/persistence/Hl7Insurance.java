package com.hl7parser.fileprocess.consumer.persistence;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** IN1 insurance coverage; set ID 1 is normally primary, 2 secondary. */
@Entity
@Table(name = "hl7_insurance")
@Getter
@Setter
@NoArgsConstructor
public class Hl7Insurance extends StagingChildEntity {

    private String planId;
    private String planName;
    private String planType;
    private String companyId;
    private String companyName;
    private String companyAddressLine1;
    private String companyCity;
    private String companyState;
    private String companyPostalCode;
    private String companyPhone;
    private String groupNumber;
    private String groupName;
    private String policyNumber;
    private String memberId;
    private String insuredName;
    private String insuredRelationshipCode;
    private String insuredRelationshipText;
    private LocalDate insuredDateOfBirth;
    private LocalDate effectiveDate;
    private LocalDate expirationDate;
    private String coordinationPriority;
}
