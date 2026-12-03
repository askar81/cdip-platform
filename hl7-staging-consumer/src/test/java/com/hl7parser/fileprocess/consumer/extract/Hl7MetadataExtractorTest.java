package com.hl7parser.fileprocess.consumer.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import com.hl7parser.fileprocess.common.Hl7Contexts;

class Hl7MetadataExtractorTest {

    private final Hl7MetadataExtractor extractor = new Hl7MetadataExtractor(Hl7Contexts.newLenientContext());

    @Test
    void extractsIdentifiersFromAdtA08() {
        Hl7PatientMetadata metadata = extractor.extract(String.join("\r",
                "MSH|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080101||ADT^A08^ADT_A01|MSG00001|P|2.5.1",
                "EVN|A08|20260929080101",
                "PID|1||999-11-2222^^^USSSA^SS~MRN100001^^^HOSP_A^MR||DOE^JANE^A||19800412|F",
                "PV1|1|O"));

        assertThat(metadata.mrn()).isEqualTo("MRN100001");
        assertThat(metadata.patientName()).isEqualTo("DOE, JANE A");
        assertThat(metadata.dateOfBirth()).isEqualTo(LocalDate.of(1980, 4, 12));
        assertThat(metadata.eventType()).isEqualTo("ADT");
        assertThat(metadata.triggerEvent()).isEqualTo("A08");
        assertThat(metadata.messageControlId()).isEqualTo("MSG00001");
        assertThat(metadata.sendingApplication()).isEqualTo("EPIC");
        assertThat(metadata.sendingFacility()).isEqualTo("HOSP_A");
    }

    @Test
    void extractsFromPidNestedInAdtA40PatientGroupAndOlderVersion() {
        Hl7PatientMetadata metadata = extractor.extract(String.join("\n",
                "MSH|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080310||ADT^A40|MSG00003-2|P|2.3",
                "EVN|A40|20260929080310",
                "PID|2||MRN100004^^^HOSP_A^MR||GREEN^ROBERT||196512301015",
                "MRG|MRN900004^^^HOSP_A^MR"));

        assertThat(metadata.mrn()).isEqualTo("MRN100004");
        assertThat(metadata.patientName()).isEqualTo("GREEN, ROBERT");
        assertThat(metadata.dateOfBirth()).isEqualTo(LocalDate.of(1965, 12, 30));
        assertThat(metadata.triggerEvent()).isEqualTo("A40");
    }

    @Test
    void rejectsMessageWithoutPatientIdentifier() {
        assertThatThrownBy(() -> extractor.extract(String.join("\r",
                "MSH|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080101||ADT^A08^ADT_A01|MSG1|P|2.5.1",
                "EVN|A08|20260929080101",
                "PID|1||||DOE^JANE")))
                .isInstanceOf(Hl7ExtractionException.class)
                .hasMessageContaining("PID-3");
    }

    @Test
    void rejectsNonHl7Payload() {
        assertThatThrownBy(() -> extractor.extract("{\"not\":\"hl7\"}"))
                .isInstanceOf(Hl7ExtractionException.class);
    }
}
