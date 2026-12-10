package com.cdip.producer.service;

import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.cdip.common.event.KnownEventTypes;
import com.cdip.producer.persistence.EventTypeCatalogEntry;
import com.cdip.producer.persistence.EventTypeCatalogRepository;

import jakarta.annotation.PostConstruct;

/**
 * Caches the active rows of {@code event_type_catalog} (section 4): a configurable list of
 * event type codes, not a Java enum. Backs validation rule REQ-02 (eventType must be in the
 * catalog).
 */
@Service
public class EventTypeCatalogCache {

    private static final Logger log = LoggerFactory.getLogger(EventTypeCatalogCache.class);

    private final EventTypeCatalogRepository repository;
    private final AtomicReference<Set<String>> activeCodes = new AtomicReference<>(
            KnownEventTypes.SEED.stream().map(KnownEventTypes.Seed::code).collect(Collectors.toUnmodifiableSet()));

    public EventTypeCatalogCache(EventTypeCatalogRepository repository) {
        this.repository = repository;
    }

    @PostConstruct
    @Scheduled(fixedDelayString = "${cdip.event-type-catalog.refresh-interval:30s}")
    public void refresh() {
        try {
            List<EventTypeCatalogEntry> active = repository.findAllByActiveTrue();
            activeCodes.set(active.stream().map(EventTypeCatalogEntry::getCode).collect(Collectors.toUnmodifiableSet()));
            log.debug("Loaded {} active event type(s)", active.size());
        } catch (RuntimeException e) {
            log.warn("Could not refresh event_type_catalog; keeping the previous {} cached code(s)",
                    activeCodes.get().size(), e);
        }
    }

    public boolean isKnown(String eventType) {
        return eventType != null && activeCodes.get().contains(eventType);
    }
}
