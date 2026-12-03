package com.hl7parser.fileprocess.consumer.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** NK1 next of kin / emergency contact. */
@Entity
@Table(name = "hl7_patient_contact")
@Getter
@Setter
@NoArgsConstructor
public class Hl7PatientContact extends StagingChildEntity {

    private String name;
    private String relationshipCode;
    private String relationshipText;
    private String contactRole;
    private String addressLine1;
    private String addressLine2;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    private String homePhone;
    private String businessPhone;
    private String email;
}
