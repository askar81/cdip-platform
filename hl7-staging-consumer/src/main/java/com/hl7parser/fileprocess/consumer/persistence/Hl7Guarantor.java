package com.hl7parser.fileprocess.consumer.persistence;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** GT1 guarantor: the party financially responsible for the account. */
@Entity
@Table(name = "hl7_guarantor")
@Getter
@Setter
@NoArgsConstructor
public class Hl7Guarantor extends StagingChildEntity {

    private String guarantorNumber;
    private String name;
    private String guarantorType;
    private String relationshipCode;
    private String relationshipText;
    private LocalDate dateOfBirth;
    private String sex;
    private String addressLine1;
    private String city;
    private String state;
    private String postalCode;
    private String homePhone;
    private String businessPhone;
}
