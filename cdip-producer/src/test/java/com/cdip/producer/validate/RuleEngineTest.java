package com.cdip.producer.validate;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.cdip.common.config.ResolvedTenantConfig;
import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.common.event.body.Body;
import com.cdip.common.event.body.Patient;

/**
 * Exercises the Layer 2-4 engine (section 5) across representative rules from each layer, and the
 * short-circuit contract: a REJECT in one layer stops the layers after it.
 */
class RuleEngineTest {

    private static final Set<String> KNOWN_EVENT_TYPES = KnownEventTypes.SEED.stream()
            .map(KnownEventTypes.Seed::code)
            .collect(Collectors.toUnmodifiableSet());

    private final RuleEngine engine = new RuleEngine();
    private final FakeValidationReferenceData referenceData = new FakeValidationReferenceData();

    private ValidationContext context(String expectedFacilityId) {
        return new ValidationContext(
                ResolvedTenantConfig.defaultsFor("tenant-1"),
                expectedFacilityId,
                KNOWN_EVENT_TYPES::contains,
                ruleId -> RuleCatalog.DEFAULT_SEVERITY.getOrDefault(ruleId, Severity.WARN),
                referenceData,
                Clock.fixed(EventFixtures.NOW, ZoneOffset.UTC));
    }

    @Test
    void validEventProducesNoViolations() {
        ValidationOutcome outcome = engine.validate(EventFixtures.admittedEvent(), context("facility-1"));

        assertThat(outcome.rejected()).isFalse();
        assertThat(outcome.violations()).isEmpty();
    }

    @Test
    void missingPatientFieldsRejectInReqLayerAndShortCircuit() {
        CanonicalEvent event = EventFixtures.admittedEvent();
        Body blankPatientBody = new Body(null, event.body().encounter(), null, null, null, null, null, null, null, null);
        CanonicalEvent withoutPatient = EventFixtures.withBody(event, blankPatientBody);

        ValidationOutcome outcome = engine.validate(withoutPatient, context("facility-1"));

        assertThat(outcome.rejected()).isTrue();
        assertThat(outcome.violations())
                .extracting(RuleViolation::ruleId)
                .contains("REQ-04", "REQ-05", "REQ-06")
                .noneMatch(id -> id.startsWith("FMT") || id.startsWith("BUS"));
    }

    @Test
    void fmtWarnSeverityStillLetsBusLayerRun() {
        CanonicalEvent event = withInvalidSex(EventFixtures.admittedEvent());

        // facility mismatch only fires if the BUS layer actually runs after the FMT warning.
        ValidationOutcome outcome = engine.validate(event, context("facility-9"));

        assertThat(outcome.rejected()).isTrue();
        assertThat(outcome.violations())
                .extracting(RuleViolation::ruleId)
                .contains("FMT-04", "BUS-01");
        assertThat(outcome.violations().stream().filter(v -> v.ruleId().equals("FMT-04")).findFirst())
                .get()
                .extracting(RuleViolation::severity)
                .isEqualTo(Severity.WARN);
    }

    @Test
    void fmtRejectStopsBusLayer() {
        CanonicalEvent event = withFutureBirthDate(EventFixtures.admittedEvent());

        // facility mismatch would fire here too, if the BUS layer ran - it must not.
        ValidationOutcome outcome = engine.validate(event, context("facility-9"));

        assertThat(outcome.rejected()).isTrue();
        assertThat(outcome.violations())
                .extracting(RuleViolation::ruleId)
                .contains("FMT-02")
                .noneMatch(id -> id.startsWith("BUS"));
    }

    @Test
    void busWarnsWhenTransferNamesAnUnstagedVisit() {
        CanonicalEvent event = EventFixtures.withEventType(EventFixtures.admittedEvent(), KnownEventTypes.PATIENT_TRANSFERRED);

        ValidationOutcome outcome = engine.validate(event, context("facility-1"));

        assertThat(outcome.rejected()).isFalse();
        assertThat(outcome.violations())
                .filteredOn(v -> v.ruleId().equals("BUS-03"))
                .hasSize(1)
                .allMatch(v -> v.severity() == Severity.WARN);
    }

    @Test
    void busDoesNotWarnWhenTheVisitIsAlreadyStaged() {
        referenceData.stageVisit("tenant-1", "facility-1", "MRN100001",
                new StagedVisit("V0001", EventFixtures.NOW.minusSeconds(3600), null));
        CanonicalEvent event = EventFixtures.withEventType(EventFixtures.admittedEvent(), KnownEventTypes.PATIENT_TRANSFERRED);

        ValidationOutcome outcome = engine.validate(event, context("facility-1"));

        assertThat(outcome.rejected()).isFalse();
        assertThat(outcome.violations()).extracting(RuleViolation::ruleId).doesNotContain("BUS-03");
    }

    private static CanonicalEvent withInvalidSex(CanonicalEvent event) {
        return EventFixtures.withBody(event, withPatient(event, "X"));
    }

    private static CanonicalEvent withFutureBirthDate(CanonicalEvent event) {
        Patient original = event.body().patient();
        Patient futureDob = new Patient(original.mrn(), original.accountNumber(), original.priorMrn(),
                original.familyName(), original.givenName(), original.middleName(), original.namePrefix(),
                original.nameSuffix(), original.motherMaidenName(), LocalDate.of(2099, 1, 1), original.sex(),
                original.raceCode(), original.raceText(), original.ethnicityCode(), original.ethnicityText(),
                original.maritalStatus(), original.primaryLanguage(), original.religion(), original.addressLine1(),
                original.addressLine2(), original.city(), original.state(), original.postalCode(), original.country(),
                original.county(), original.homePhone(), original.businessPhone(), original.email(),
                original.ssnLast4(), original.deathAt(), original.deathIndicator());
        return EventFixtures.withBody(event, new Body(futureDob, event.body().encounter(), null, null, null, null,
                null, null, null, null));
    }

    private static Body withPatient(CanonicalEvent event, String sex) {
        Patient original = event.body().patient();
        Patient withSex = new Patient(original.mrn(), original.accountNumber(), original.priorMrn(),
                original.familyName(), original.givenName(), original.middleName(), original.namePrefix(),
                original.nameSuffix(), original.motherMaidenName(), original.dateOfBirth(), sex,
                original.raceCode(), original.raceText(), original.ethnicityCode(), original.ethnicityText(),
                original.maritalStatus(), original.primaryLanguage(), original.religion(), original.addressLine1(),
                original.addressLine2(), original.city(), original.state(), original.postalCode(), original.country(),
                original.county(), original.homePhone(), original.businessPhone(), original.email(),
                original.ssnLast4(), original.deathAt(), original.deathIndicator());
        return new Body(withSex, event.body().encounter(), null, null, null, null, null, null, null, null);
    }
}
