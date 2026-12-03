package com.hl7parser.fileprocess.producer.split;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.hl7parser.fileprocess.common.Hl7Contexts;

class Hl7BatchSplitterTest {

    private static final String BATCH = String.join("\r\n",
            "FHS|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080000",
            "BHS|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080000",
            "MSH|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080101||ADT^A08^ADT_A01|MSG00001|P|2.5.1",
            "EVN|A08|20260929080101",
            "PID|1||MRN100001^^^HOSP_A^MR||DOE^JANE^A||19800412|F",
            "PV1|1|O",
            "MSH|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080310||ADT^A40^ADT_A39|MSG00003|P|2.5.1",
            "EVN|A40|20260929080310",
            "PID|1||MRN100003^^^HOSP_A^MR||BROWN^ALICE||19900221|F",
            "MRG|MRN900003^^^HOSP_A^MR",
            "PID|2||MRN100004^^^HOSP_A^MR||GREEN^ROBERT||19651230|M",
            "MRG|MRN900004^^^HOSP_A^MR",
            "MSH|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080415||ADT^A08^ADT_A01|MSG00004|P|2.5.1",
            "EVN|A08|20260929080415",
            "PID|1||MRN100005^^^HOSP_A^MR||WHITE^EMMA||20010719|F",
            "@@ corrupted line",
            "BTS|3",
            "FTS|1");

    private final Hl7BatchSplitter splitter = new Hl7BatchSplitter(Hl7Contexts.newLenientContext());

    @Test
    void splitsBatchIntoSinglePatientMessagesAndQuarantinesMalformedOnes() throws Exception {
        List<Hl7PatientMessage> published = new ArrayList<>();
        List<RejectedHl7Message> rejected = new ArrayList<>();

        SplitSummary summary = splitter.split("adt_batch.hl7",
                new BufferedReader(new StringReader(BATCH)), published::add, rejected::add);

        assertThat(summary.messagesRead()).isEqualTo(3);
        assertThat(summary.patientEvents()).isEqualTo(3);
        assertThat(summary.rejected()).isEqualTo(1);
        assertThat(summary.batchCountMismatch()).isFalse();

        assertThat(published).extracting(Hl7PatientMessage::messageControlId)
                .containsExactly("MSG00001", "MSG00003-1", "MSG00003-2");
        assertThat(published).extracting(Hl7PatientMessage::mrn)
                .containsExactly("MRN100001", "MRN100003", "MRN100004");
        assertThat(published).extracting(Hl7PatientMessage::messageType)
                .containsExactly("ADT^A08", "ADT^A40", "ADT^A40");

        Hl7PatientMessage secondMergePatient = published.get(2);
        assertThat(secondMergePatient.payload())
                .contains("PID|2||MRN100004")
                .doesNotContain("MRN100003")
                .contains("MRG|MRN900004");

        assertThat(rejected).singleElement().satisfies(r -> {
            assertThat(r.messageSequence()).isEqualTo(3);
            assertThat(r.reason()).contains("Invalid segment identifier");
        });
    }

    @Test
    void trackingIdsAreDeterministicAcrossRuns() throws Exception {
        List<Hl7PatientMessage> first = new ArrayList<>();
        List<Hl7PatientMessage> second = new ArrayList<>();

        splitter.split("adt_batch.hl7", new BufferedReader(new StringReader(BATCH)), first::add, r -> { });
        splitter.split("adt_batch.hl7", new BufferedReader(new StringReader(BATCH)), second::add, r -> { });

        assertThat(first).extracting(Hl7PatientMessage::trackingId)
                .doesNotHaveDuplicates()
                .containsExactlyElementsOf(second.stream().map(Hl7PatientMessage::trackingId).toList());
    }

    @Test
    void strayLeadingSegmentsAreRejectedWithoutStoppingTheFile() throws Exception {
        String input = String.join("\n",
                "PID|1||ORPHAN^^^HOSP_A^MR",
                "MSH|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080101||ADT^A08^ADT_A01|MSG1|P|2.5.1",
                "EVN|A08|20260929080101",
                "PID|1||MRN1^^^HOSP_A^MR||DOE^JANE||19800412|F");
        List<Hl7PatientMessage> published = new ArrayList<>();
        List<RejectedHl7Message> rejected = new ArrayList<>();

        splitter.split("stray.hl7", new BufferedReader(new StringReader(input)), published::add, rejected::add);

        assertThat(published).hasSize(1);
        assertThat(rejected).singleElement().extracting(RejectedHl7Message::lineNumber).isEqualTo(1);
    }
}
