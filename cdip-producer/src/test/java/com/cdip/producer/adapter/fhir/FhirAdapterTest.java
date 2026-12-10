package com.cdip.producer.adapter.fhir;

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

class FhirAdapterTest {

    private final FhirAdapter adapter = new FhirAdapter();

    private static final AdapterContext CONTEXT = new AdapterContext("tenant-1", "facility-1", "feed-fhir", "1",
            "bundle.json", Instant.parse("2026-12-10T12:00:00Z"), null, List.of());

    private static final String BUNDLE = """
            {
              "resourceType": "Bundle",
              "type": "collection",
              "entry": [
                {
                  "resource": {
                    "resourceType": "Practitioner",
                    "id": "practitioner-1",
                    "name": [ { "family": "Smith", "given": [ "John" ] } ]
                  }
                },
                {
                  "resource": {
                    "resourceType": "Patient",
                    "id": "patient-1",
                    "identifier": [
                      { "value": "MRN100001",
                        "type": { "coding": [ { "code": "MR" } ] } }
                    ],
                    "name": [ { "family": "Doe", "given": [ "Jane" ] } ],
                    "gender": "female",
                    "birthDate": "1980-05-12",
                    "address": [ { "line": [ "123 Main St" ], "city": "Springfield", "state": "IL",
                      "postalCode": "62704", "country": "USA" } ],
                    "telecom": [ { "system": "phone", "value": "5551234567", "use": "home" } ]
                  }
                },
                {
                  "resource": {
                    "resourceType": "Encounter",
                    "id": "encounter-1",
                    "status": "in-progress",
                    "class": { "code": "IMP" },
                    "subject": { "reference": "Patient/patient-1" },
                    "participant": [
                      { "type": [ { "coding": [ { "code": "ATND" } ] } ],
                        "individual": { "reference": "Practitioner/practitioner-1" } }
                    ],
                    "period": { "start": "2026-12-10T09:00:00Z" },
                    "identifier": [ { "value": "V0001" } ]
                  }
                },
                {
                  "resource": {
                    "resourceType": "Condition",
                    "subject": { "reference": "Patient/patient-1" },
                    "code": { "coding": [ { "code": "J18.9", "display": "Pneumonia", "system": "http://hl7.org/fhir/sid/icd-10-cm" } ] },
                    "recordedDate": "2026-12-10T09:05:00Z"
                  }
                },
                {
                  "resource": {
                    "resourceType": "AllergyIntolerance",
                    "patient": { "reference": "Patient/patient-1" },
                    "code": { "coding": [ { "code": "7980", "display": "Penicillin" } ] },
                    "criticality": "high",
                    "reaction": [ { "manifestation": [ { "text": "Rash" } ] } ]
                  }
                },
                {
                  "resource": {
                    "resourceType": "Observation",
                    "status": "final",
                    "subject": { "reference": "Patient/patient-1" },
                    "code": { "coding": [ { "code": "8310-5", "display": "Body temperature", "system": "http://loinc.org" } ] },
                    "valueQuantity": { "value": 37.2, "unit": "Cel" },
                    "effectiveDateTime": "2026-12-10T09:10:00Z"
                  }
                },
                {
                  "resource": {
                    "resourceType": "RelatedPerson",
                    "patient": { "reference": "Patient/patient-1" },
                    "name": [ { "family": "Doe", "given": [ "John" ] } ],
                    "relationship": [ { "coding": [ { "code": "SPO" } ], "text": "Spouse" } ],
                    "telecom": [ { "system": "phone", "value": "5559876543", "use": "home" } ]
                  }
                }
              ]
            }
            """;

    @Test
    void mapsAFhirBundleIntoACanonicalEvent() {
        AdapterOutcome outcome = adapter.adapt(BUNDLE.getBytes(StandardCharsets.UTF_8), CONTEXT);

        assertThat(outcome.rejections()).isEmpty();
        assertThat(outcome.events()).hasSize(1);
        CanonicalEvent event = outcome.events().get(0);

        assertThat(event.eventType()).isEqualTo(KnownEventTypes.PATIENT_ADMITTED);
        assertThat(event.tenantId()).isEqualTo("tenant-1");
        assertThat(event.source().feedId()).isEqualTo("feed-fhir");

        assertThat(event.body().patient().mrn()).isEqualTo("MRN100001");
        assertThat(event.body().patient().familyName()).isEqualTo("Doe");
        assertThat(event.body().patient().givenName()).isEqualTo("Jane");
        assertThat(event.body().patient().sex()).isEqualTo("F");
        assertThat(event.body().patient().dateOfBirth()).isEqualTo(LocalDate.of(1980, 5, 12));
        assertThat(event.body().patient().city()).isEqualTo("Springfield");
        assertThat(event.body().patient().homePhone()).isEqualTo("5551234567");

        assertThat(event.body().encounter().visitNumber()).isEqualTo("V0001");
        assertThat(event.body().encounter().patientClass()).isEqualTo("IMP");
        assertThat(event.body().encounter().attendingDoctorName()).isEqualTo("John Smith");
        assertThat(event.body().encounter().admitAt()).isEqualTo(Instant.parse("2026-12-10T09:00:00Z"));
        assertThat(event.occurredAt()).isEqualTo(Instant.parse("2026-12-10T09:00:00Z"));

        assertThat(event.body().diagnoses()).hasSize(1);
        assertThat(event.body().diagnoses().get(0).code()).isEqualTo("J18.9");

        assertThat(event.body().allergies()).hasSize(1);
        assertThat(event.body().allergies().get(0).allergenCode()).isEqualTo("7980");
        assertThat(event.body().allergies().get(0).reactions()).containsExactly("Rash");

        assertThat(event.body().observations()).hasSize(1);
        assertThat(event.body().observations().get(0).observationCode()).isEqualTo("8310-5");
        assertThat(event.body().observations().get(0).codingSystem()).isEqualTo("http://loinc.org");

        assertThat(event.body().contacts()).hasSize(1);
        assertThat(event.body().contacts().get(0).name()).isEqualTo("John Doe");
    }

    @Test
    void rejectsContentThatIsNotValidFhirJson() {
        AdapterOutcome outcome = adapter.adapt("{ not json".getBytes(StandardCharsets.UTF_8), CONTEXT);

        assertThat(outcome.events()).isEmpty();
        assertThat(outcome.rejections()).hasSize(1);
        assertThat(outcome.rejections().get(0).ruleId()).isEqualTo("STR-05");
    }

    @Test
    void rejectsAFileWithNoPatientResource() {
        String noPatient = """
                { "resourceType": "Bundle", "type": "collection", "entry": [
                  { "resource": { "resourceType": "Observation", "status": "final",
                    "code": { "coding": [ { "code": "8310-5" } ] } } }
                ] }
                """;

        AdapterOutcome outcome = adapter.adapt(noPatient.getBytes(StandardCharsets.UTF_8), CONTEXT);

        assertThat(outcome.events()).isEmpty();
        assertThat(outcome.rejections()).hasSize(1);
        assertThat(outcome.rejections().get(0).ruleId()).isEqualTo("STR-06");
    }
}
