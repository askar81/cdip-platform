package com.cdip.producer.adapter.hl7;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.TreeMap;

import org.junit.jupiter.api.Test;

import com.cdip.common.Hl7Contexts;
import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.common.event.body.Charge;
import com.cdip.common.event.body.Diagnosis;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.AdapterOutcome;
import com.cdip.producer.split.Hl7BatchSplitter;

class Hl7AdapterTest {

    private final Hl7Adapter adapter = new Hl7Adapter(
            new Hl7BatchSplitter(Hl7Contexts.newLenientContext()), Hl7Contexts.newLenientContext());

    private static final AdapterContext CONTEXT = new AdapterContext("tenant-1", "facility-1", "feed-1", "1",
            "adt.hl7", Instant.parse("2026-12-10T12:00:00Z"), null, java.util.List.of());

    @Test
    void mapsAChargeMessageWithPatientEncounterChargesAndDiagnosesIntoACanonicalEvent() {
        // DFT^P03 (not ADT^A01): DG1 and FT1 both belong to the DFT_P03 structure HAPI parses this
        // as, so they are guaranteed to be reachable via message.getAll(...) after parsing.
        String message = segment("MSH", Map.of(1, "^~\\&", 2, "EPIC", 3, "HOSP_A", 4, "STAGING", 5, "HL7FP",
                6, "20261210090000", 8, "DFT^P03^DFT_P03", 9, "MSG0001", 10, "P", 11, "2.5.1"), 11)
                + "\r" + segment("EVN", Map.of(1, "P03", 2, "20261210090000"), 2)
                + "\r" + segment("PID", pidFields(), 22)
                + "\r" + segment("PV1", pv1Fields(), 45)
                + "\r" + segment("DG1", Map.of(1, "1", 3, "J18.9^Pneumonia^ICD10", 6, "A"), 6)
                + "\r" + segment("FT1", Map.of(1, "1", 6, "CG", 7, "99284^ED visit^CPT", 10, "1", 11, "850.00",
                        19, "1"), 19)
                + "\r";

        AdapterOutcome outcome = adapter.adapt(message.getBytes(StandardCharsets.UTF_8), CONTEXT);

        assertThat(outcome.rejections()).isEmpty();
        assertThat(outcome.events()).hasSize(1);
        CanonicalEvent event = outcome.events().get(0);

        assertThat(event.eventType()).isEqualTo(KnownEventTypes.CHARGES_POSTED);
        assertThat(event.tenantId()).isEqualTo("tenant-1");
        assertThat(event.facilityId()).isEqualTo("facility-1");
        assertThat(event.source().feedId()).isEqualTo("feed-1");

        assertThat(event.body().patient().mrn()).isEqualTo("MRN100001");
        assertThat(event.body().patient().familyName()).isEqualTo("DOE");
        assertThat(event.body().patient().givenName()).isEqualTo("JANE");
        assertThat(event.body().patient().dateOfBirth()).isEqualTo(java.time.LocalDate.of(1980, 5, 12));
        assertThat(event.body().patient().sex()).isEqualTo("F");
        assertThat(event.body().patient().ssnLast4()).isEqualTo("6789");

        assertThat(event.body().encounter().visitNumber()).isEqualTo("V0001");
        assertThat(event.body().encounter().patientClass()).isEqualTo("I");
        assertThat(event.body().encounter().pointOfCare()).isEqualTo("ICU");
        assertThat(event.body().encounter().attendingDoctorName()).isEqualTo("JOHN SMITH");
        assertThat(event.body().encounter().admitAt()).isEqualTo(Instant.parse("2026-12-10T09:00:00Z"));

        assertThat(event.body().diagnoses()).extracting(Diagnosis::code).containsExactly("J18.9");
        assertThat(event.body().charges()).hasSize(1);
        Charge charge = event.body().charges().get(0);
        assertThat(charge.code()).isEqualTo("99284");
        assertThat(charge.amount()).isEqualTo(new java.math.BigDecimal("850.00"));
        assertThat(charge.diagnosisCodes()).containsExactly("J18.9");
    }

    @Test
    void rejectsAMalformedSegmentWithAStructuralRuleId() {
        String message = segment("MSH", Map.of(1, "^~\\&", 8, "ADT^A01", 9, "MSG0002", 10, "P", 11, "2.5.1"), 11)
                + "\r" + "ZZZ not a valid segment" + "\r";

        AdapterOutcome outcome = adapter.adapt(message.getBytes(StandardCharsets.UTF_8), CONTEXT);

        assertThat(outcome.events()).isEmpty();
        assertThat(outcome.rejections()).hasSize(1);
        assertThat(outcome.rejections().get(0).ruleId()).isEqualTo("STR-02");
    }

    private static Map<Integer, String> pidFields() {
        Map<Integer, String> fields = new TreeMap<>();
        fields.put(1, "1");
        fields.put(3, "MRN100001^^^HOSP_A^MR");
        fields.put(5, "DOE^JANE^A");
        fields.put(7, "19800512");
        fields.put(8, "F");
        fields.put(10, "2106-3^White");
        fields.put(11, "123 MAIN ST^APT 4^SPRINGFIELD^IL^62704^USA");
        fields.put(12, "COOK");
        fields.put(13, "5551234567");
        fields.put(16, "M");
        fields.put(18, "ACCT1001");
        fields.put(19, "123456789");
        fields.put(22, "2135-2^Hispanic");
        return fields;
    }

    private static Map<Integer, String> pv1Fields() {
        Map<Integer, String> fields = new TreeMap<>();
        fields.put(1, "1");
        fields.put(2, "I");
        fields.put(3, "ICU^101^A^MAIN");
        fields.put(4, "E");
        fields.put(7, "D1^SMITH^JOHN");
        fields.put(10, "MED^Medicine");
        fields.put(14, "1^Physician Referral");
        fields.put(18, "E");
        fields.put(19, "V0001");
        fields.put(20, "SELF^Self Pay");
        fields.put(44, "20261210090000");
        return fields;
    }

    /** Builds {@code ID|f1|f2|...|fN} from a sparse 1-based field map, blank-padding the rest. */
    private static String segment(String id, Map<Integer, String> fields, int maxField) {
        StringBuilder sb = new StringBuilder(id);
        for (int i = 1; i <= maxField; i++) {
            sb.append('|').append(fields.getOrDefault(i, ""));
        }
        return sb.toString();
    }
}
