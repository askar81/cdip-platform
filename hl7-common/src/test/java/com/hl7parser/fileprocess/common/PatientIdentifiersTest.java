package com.hl7parser.fileprocess.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import ca.uhn.hl7v2.HapiContext;
import ca.uhn.hl7v2.model.Message;

class PatientIdentifiersTest {

    private final HapiContext context = Hl7Contexts.newLenientContext();

    @Test
    void prefersRepetitionTypedAsMedicalRecordNumber() throws Exception {
        Message message = context.getPipeParser().parse(String.join("\r",
                "MSH|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080101||ADT^A08^ADT_A01|MSG1|P|2.5.1",
                "EVN|A08|20260929080101",
                "PID|1||999-11-2222^^^USSSA^SS~MRN100001^^^HOSP_A^MR||DOE^JANE||19800412|F"));

        assertThat(PatientIdentifiers.resolveMrn(message)).contains("MRN100001");
    }

    @Test
    void fallsBackToFirstIdentifierWhenNoneTypedAsMrn() throws Exception {
        Message message = context.getPipeParser().parse(String.join("\r",
                "MSH|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080101||ADT^A08^ADT_A01|MSG1|P|2.3",
                "EVN|A08|20260929080101",
                "PID|1||44556677||DOE^JANE||19800412|F"));

        assertThat(PatientIdentifiers.resolveMrn(message)).contains("44556677");
    }

    @Test
    void returnsEmptyWhenPid3IsBlank() throws Exception {
        Message message = context.getPipeParser().parse(String.join("\r",
                "MSH|^~\\&|EPIC|HOSP_A|STAGING|HL7FP|20260929080101||ADT^A08^ADT_A01|MSG1|P|2.5.1",
                "EVN|A08|20260929080101",
                "PID|1||||DOE^JANE||19800412|F"));

        assertThat(PatientIdentifiers.resolveMrn(message)).isEmpty();
    }
}
