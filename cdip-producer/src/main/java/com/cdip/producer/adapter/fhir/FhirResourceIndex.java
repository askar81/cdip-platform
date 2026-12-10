package com.cdip.producer.adapter.fhir;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.hl7.fhir.r4.model.Bundle;
import org.hl7.fhir.r4.model.Reference;
import org.hl7.fhir.r4.model.Resource;

/**
 * Every resource a bundle carries, keyed so a {@link Reference} elsewhere in the same bundle can
 * be resolved back to it. FHIR composes by reference (a doctor on an Encounter, a payor on a
 * Coverage) rather than inlining, so mapping needs this even for the common, single-file-per-event
 * bundles this adapter targets; a reference to a resource outside the bundle resolves to null and
 * the mapper falls back to the reference's display text, if any.
 */
final class FhirResourceIndex {

    private final Map<String, Resource> byKey = new HashMap<>();
    private final List<Resource> all;

    private FhirResourceIndex(List<Resource> all) {
        this.all = all;
    }

    static FhirResourceIndex of(Resource root) {
        if (root instanceof Bundle bundle) {
            List<Resource> resources = bundle.getEntry().stream()
                    .map(Bundle.BundleEntryComponent::getResource)
                    .filter(r -> r != null)
                    .toList();
            FhirResourceIndex index = new FhirResourceIndex(resources);
            for (Bundle.BundleEntryComponent entry : bundle.getEntry()) {
                if (entry.getResource() == null) {
                    continue;
                }
                if (entry.getFullUrl() != null) {
                    index.byKey.put(entry.getFullUrl(), entry.getResource());
                }
                index.byKey.put(key(entry.getResource()), entry.getResource());
            }
            return index;
        }
        FhirResourceIndex index = new FhirResourceIndex(List.of(root));
        index.byKey.put(key(root), root);
        return index;
    }

    <T extends Resource> List<T> ofType(Class<T> type) {
        return all.stream().filter(type::isInstance).map(type::cast).toList();
    }

    Resource resolve(Reference reference) {
        if (reference == null || reference.getReference() == null) {
            return null;
        }
        return byKey.get(reference.getReference());
    }

    private static String key(Resource resource) {
        return resource.getResourceType().name() + "/" + resource.getIdPart();
    }
}
