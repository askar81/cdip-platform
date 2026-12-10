package com.cdip.producer.adapter;

import java.util.List;

import com.cdip.common.event.CanonicalEvent;

/**
 * @param events     every canonical event the adapter could build, in file order
 * @param rejections every record it could not (Layer 1 / STR failures)
 */
public record AdapterOutcome(List<CanonicalEvent> events, List<AdapterRejection> rejections) {

    public static AdapterOutcome empty() {
        return new AdapterOutcome(List.of(), List.of());
    }
}
