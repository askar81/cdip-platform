package com.hl7parser.fileprocess.consumer.persistence;

import java.time.LocalDate;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** AL1 allergy. */
@Entity
@Table(name = "hl7_allergy")
@Getter
@Setter
@NoArgsConstructor
public class Hl7Allergy extends StagingChildEntity {

    private String allergenType;
    private String allergenCode;
    private String allergenText;
    private String severity;
    private String reactions;
    private LocalDate identifiedDate;
}
