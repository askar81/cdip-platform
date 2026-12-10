package com.cdip.producer.validate;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.common.event.Source;
import com.cdip.common.event.SourceFormat;
import com.cdip.common.event.body.Body;
import com.cdip.common.event.body.Charge;
import com.cdip.common.event.body.Encounter;
import com.cdip.common.event.body.Patient;

/** Baseline valid canonical events for the validation engine tests. */
final class EventFixtures {

    static final Instant NOW = Instant.parse("2026-12-10T12:00:00Z");

    private EventFixtures() {
    }

    static Patient validPatient() {
        return new Patient("MRN100001", null, null, "Doe", "Jane", null, null, null, null,
                LocalDate.of(1980, 5, 12), "F", null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    static Encounter admitEncounter() {
        return new Encounter("V0001", "I", "E", "ICU", null, null, "MAIN", "MED", null, null, null,
                "D1", "Smith", null, null, null, null, null, NOW.minusSeconds(3600), null, "Chest pain");
    }

    static CanonicalEvent admittedEvent() {
        Body body = new Body(validPatient(), admitEncounter(), List.of(), null, List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of());
        return new CanonicalEvent("1.0", KnownEventTypes.PATIENT_ADMITTED, "tracking-1", "tenant-1",
                "facility-1", source(), NOW, NOW, null, null, body);
    }

    static CanonicalEvent withBody(CanonicalEvent event, Body body) {
        return new CanonicalEvent(event.schemaVersion(), event.eventType(), event.trackingId(), event.tenantId(),
                event.facilityId(), event.source(), event.occurredAt(), event.receivedAt(), event.contentHash(),
                event.keyId(), body);
    }

    static CanonicalEvent withEventType(CanonicalEvent event, String eventType) {
        return new CanonicalEvent(event.schemaVersion(), eventType, event.trackingId(), event.tenantId(),
                event.facilityId(), event.source(), event.occurredAt(), event.receivedAt(), event.contentHash(),
                event.keyId(), event.body());
    }

    static Source source() {
        return new Source(SourceFormat.HL7V2, "feed-1", "1", "file-1", "1.1", "MSG1");
    }

    static Charge validCharge() {
        return new Charge(1, "TXN1", "CG", NOW.minusSeconds(1800), null, "99284", "ED visit", "99284",
                "ED visit", "CPT", List.of(), BigDecimal.ONE, new BigDecimal("850.00"), new BigDecimal("850.00"),
                null, List.of(), null, null);
    }
}
