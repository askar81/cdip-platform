package com.cdip.producer.validate;

import java.util.Set;

import com.cdip.common.event.KnownEventTypes;

/**
 * Which {@link com.cdip.common.event.CanonicalEvent#eventType()} values trigger which Layer 2
 * conditional-required checks. The event type catalog is configurable (section 4), but these
 * five are the ones the design calls out by name for REQ-08..11, so the sets below are fixed
 * even though the catalog itself is not.
 */
final class EventTypeClassification {

    /** REQ-08: visit number required. */
    static final Set<String> ENCOUNTER_EVENT_TYPES = Set.of(
            KnownEventTypes.PATIENT_ADMITTED,
            KnownEventTypes.PATIENT_TRANSFERRED,
            KnownEventTypes.PATIENT_DISCHARGED,
            KnownEventTypes.ADMIT_CANCELLED,
            KnownEventTypes.DISCHARGE_CANCELLED);

    static final Set<String> CANCEL_EVENT_TYPES = Set.of(
            KnownEventTypes.ADMIT_CANCELLED,
            KnownEventTypes.DISCHARGE_CANCELLED);

    private EventTypeClassification() {
    }
}
