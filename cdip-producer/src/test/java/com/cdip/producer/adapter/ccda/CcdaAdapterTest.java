package com.cdip.producer.adapter.ccda;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.AdapterOutcome;

class CcdaAdapterTest {

    private final CcdaAdapter adapter = new CcdaAdapter();

    private static final AdapterContext CONTEXT = new AdapterContext("tenant-1", "facility-1", "feed-ccda", "1",
            "discharge.xml", Instant.parse("2026-12-10T12:00:00Z"), null, List.of());

    private static final String DOCUMENT = """
            <?xml version="1.0" encoding="UTF-8"?>
            <ClinicalDocument xmlns="urn:hl7-org:v3">
              <id extension="DOC0001"/>
              <code code="18842-5" displayName="Discharge Summary"/>
              <effectiveTime value="20261210100000"/>
              <recordTarget>
                <patientRole>
                  <id extension="MRN100001"/>
                  <addr>
                    <streetAddressLine>123 Main St</streetAddressLine>
                    <city>Springfield</city>
                    <state>IL</state>
                    <postalCode>62704</postalCode>
                    <country>USA</country>
                  </addr>
                  <telecom value="tel:555-123-4567"/>
                  <patient>
                    <name>
                      <given>Jane</given>
                      <family>Doe</family>
                    </name>
                    <administrativeGenderCode code="F"/>
                    <birthTime value="19800512"/>
                  </patient>
                </patientRole>
              </recordTarget>
              <componentOf>
                <encompassingEncounter>
                  <id extension="V0001"/>
                  <code code="IMP"/>
                  <effectiveTime>
                    <low value="20261209090000"/>
                    <high value="20261210080000"/>
                  </effectiveTime>
                  <dischargeDispositionCode code="01"/>
                  <responsibleParty>
                    <assignedEntity>
                      <id extension="D1"/>
                      <assignedPerson>
                        <name><given>John</given><family>Smith</family></name>
                      </assignedPerson>
                    </assignedEntity>
                  </responsibleParty>
                </encompassingEncounter>
              </componentOf>
              <component>
                <structuredBody>
                  <component>
                    <section>
                      <templateId root="2.16.840.1.113883.10.20.22.2.5.1"/>
                      <entry>
                        <act>
                          <entryRelationship>
                            <observation>
                              <value code="J18.9" displayName="Pneumonia" codeSystemName="ICD-10-CM"/>
                              <effectiveTime><low value="20261209090000"/></effectiveTime>
                            </observation>
                          </entryRelationship>
                        </act>
                      </entry>
                    </section>
                  </component>
                  <component>
                    <section>
                      <templateId root="2.16.840.1.113883.10.20.22.2.6.1"/>
                      <entry>
                        <act>
                          <entryRelationship>
                            <observation>
                              <participant>
                                <participantRole>
                                  <playingEntity>
                                    <code code="7980" displayName="Penicillin"/>
                                  </playingEntity>
                                </participantRole>
                              </participant>
                              <entryRelationship>
                                <observation>
                                  <value displayName="Rash"/>
                                </observation>
                              </entryRelationship>
                            </observation>
                          </entryRelationship>
                        </act>
                      </entry>
                    </section>
                  </component>
                </structuredBody>
              </component>
            </ClinicalDocument>
            """;

    @Test
    void mapsADischargeSummaryIntoACanonicalEvent() {
        AdapterOutcome outcome = adapter.adapt(DOCUMENT.getBytes(StandardCharsets.UTF_8), CONTEXT);

        assertThat(outcome.rejections()).isEmpty();
        assertThat(outcome.events()).hasSize(1);
        CanonicalEvent event = outcome.events().get(0);

        assertThat(event.eventType()).isEqualTo(KnownEventTypes.PATIENT_DISCHARGED);
        assertThat(event.source().feedId()).isEqualTo("feed-ccda");

        assertThat(event.body().patient().mrn()).isEqualTo("MRN100001");
        assertThat(event.body().patient().familyName()).isEqualTo("Doe");
        assertThat(event.body().patient().givenName()).isEqualTo("Jane");
        assertThat(event.body().patient().sex()).isEqualTo("F");
        assertThat(event.body().patient().dateOfBirth()).isEqualTo(LocalDate.of(1980, 5, 12));
        assertThat(event.body().patient().city()).isEqualTo("Springfield");

        assertThat(event.body().encounter().visitNumber()).isEqualTo("V0001");
        assertThat(event.body().encounter().patientClass()).isEqualTo("IMP");
        assertThat(event.body().encounter().attendingDoctorName()).isEqualTo("John Smith");
        assertThat(event.body().encounter().admitAt()).isEqualTo(Instant.parse("2026-12-09T09:00:00Z"));
        assertThat(event.body().encounter().dischargeAt()).isEqualTo(Instant.parse("2026-12-10T08:00:00Z"));
        assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-09T09:00:00Z"));

        assertThat(event.body().diagnoses()).hasSize(1);
        assertThat(event.body().diagnoses().get(0).code()).isEqualTo("J18.9");

        assertThat(event.body().allergies()).hasSize(1);
        assertThat(event.body().allergies().get(0).allergenCode()).isEqualTo("7980");
        assertThat(event.body().allergies().get(0).reactions()).containsExactly("Rash");
    }

    @Test
    void rejectsContentThatIsNotWellFormedXml() {
        AdapterOutcome outcome = adapter.adapt("<not <valid".getBytes(StandardCharsets.UTF_8), CONTEXT);

        assertThat(outcome.events()).isEmpty();
        assertThat(outcome.rejections()).hasSize(1);
        assertThat(outcome.rejections().get(0).ruleId()).isEqualTo("STR-07");
    }

    @Test
    void rejectsADocumentWithNoPatient() {
        String noPatient = """
                <?xml version="1.0" encoding="UTF-8"?>
                <ClinicalDocument xmlns="urn:hl7-org:v3">
                  <id extension="DOC0002"/>
                </ClinicalDocument>
                """;

        AdapterOutcome outcome = adapter.adapt(noPatient.getBytes(StandardCharsets.UTF_8), CONTEXT);

        assertThat(outcome.events()).isEmpty();
        assertThat(outcome.rejections()).hasSize(1);
        assertThat(outcome.rejections().get(0).ruleId()).isEqualTo("STR-08");
    }
}
