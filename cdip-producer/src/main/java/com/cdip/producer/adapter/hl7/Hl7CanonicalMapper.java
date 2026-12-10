package com.cdip.producer.adapter.hl7;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.cdip.producer.adapter.AdapterContext;

import ca.uhn.hl7v2.HL7Exception;
import ca.uhn.hl7v2.model.Message;
import ca.uhn.hl7v2.model.Segment;
import ca.uhn.hl7v2.model.Structure;
import ca.uhn.hl7v2.util.Terser;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.common.event.Source;
import com.cdip.common.event.SourceFormat;
import com.cdip.common.event.body.Allergy;
import com.cdip.common.event.body.Body;
import com.cdip.common.event.body.Charge;
import com.cdip.common.event.body.Contact;
import com.cdip.common.event.body.Coverage;
import com.cdip.common.event.body.Diagnosis;
import com.cdip.common.event.body.Encounter;
import com.cdip.common.event.body.Guarantor;
import com.cdip.common.event.body.Observation;
import com.cdip.common.event.body.Patient;
import com.cdip.common.event.body.Procedure;

/**
 * Maps one already-parsed, already-isolated (single patient) HL7 v2 message into a canonical
 * event. PID/PV1/PV2 are always consulted; NK1/GT1/IN1/DG1/PR1/FT1/AL1/OBX are read if the
 * message structure carries them, and skipped otherwise - most ADT triggers carry none of them,
 * DFT^P03 carries FT1 (and usually DG1 for the diagnosis pointers FT1-19 refers to).
 */
public final class Hl7CanonicalMapper {

    /** MSH-9.1^MSH-9.2 -> event type catalog code (section 4). Unmapped triggers are passed through
     * verbatim so REQ-02 (not this mapper) is what rejects an event type the catalog does not know. */
    private static final Map<String, String> EVENT_TYPE_BY_TRIGGER = buildTriggerMap();

    public CanonicalEvent map(Message message, AdapterContext context, String trackingId, String sourceRecordId)
            throws HL7Exception {
        Terser terser = new Terser(message);
        Segment pid = (Segment) terser.getSegment("/.PID");
        Segment pv1 = optionalSegment(terser, "/.PV1");
        Segment pv2 = optionalSegment(terser, "/.PV2");

        Patient patient = mapPatient(pid);
        Encounter encounter = mapEncounter(pv1, pv2);
        List<Contact> contacts = mapContacts(allSegments(message, "NK1"));
        Guarantor guarantor = mapGuarantor(firstSegment(allSegments(message, "GT1")));
        List<Coverage> coverages = mapCoverages(allSegments(message, "IN1"));
        List<Diagnosis> diagnoses = mapDiagnoses(allSegments(message, "DG1"));
        List<Procedure> procedures = mapProcedures(allSegments(message, "PR1"));
        List<Charge> charges = mapCharges(allSegments(message, "FT1"), diagnoses);
        List<Allergy> allergies = mapAllergies(allSegments(message, "AL1"));
        List<Observation> observations = mapObservations(allSegments(message, "OBX"));

        Body body = new Body(patient, encounter, contacts, guarantor, coverages, diagnoses, procedures, charges,
                allergies, observations);

        String eventType = eventType(message);
        Instant occurredAt = occurredAt(message, encounter);
        Source source = new Source(SourceFormat.HL7V2, context.feedId(), context.mappingVersion(),
                context.sourceFileId(), sourceRecordId, controlId(message));

        return new CanonicalEvent(CanonicalEvent.CURRENT_SCHEMA_VERSION, eventType, trackingId, context.tenantId(),
                context.facilityId(), source, occurredAt, context.receivedAt(), null, null, body);
    }

    private Patient mapPatient(Segment pid) {
        String[] name = componentsAt(pid, 5);
        String[] mother = componentsAt(pid, 6);
        String[] race = componentsAt(pid, 10);
        String[] ethnicity = componentsAt(pid, 22);
        String[] address = componentsAt(pid, 11);
        String ssn = value(pid, 19);
        return new Patient(
                mrn(pid),
                value(pid, 18),
                null, // priorMrn: only present on MRG, not PID; set by the merge-handling path
                name[0], name[1], name[2], name[4], name[3],
                mother[0],
                Hl7Dates.parseDate(value(pid, 7)),
                value(pid, 8),
                race[0], race[1],
                ethnicity[0], ethnicity[1],
                textOf(componentsAt(pid, 16)),
                textOf(componentsAt(pid, 15)),
                textOf(componentsAt(pid, 17)),
                address[0], address[1], address[2], address[3], address[4], address[5],
                value(pid, 12),
                phone(pid, 13), phone(pid, 14),
                null, // email: no reliable XTN component across HL7 2.x versions without feed-specific config
                last4(ssn),
                Hl7Dates.parseInstant(value(pid, 29)),
                value(pid, 30));
    }

    private Encounter mapEncounter(Segment pv1, Segment pv2) {
        if (pv1 == null) {
            return null;
        }
        String[] location = componentsAt(pv1, 3);
        String[] attending = componentsAt(pv1, 7);
        String[] referring = componentsAt(pv1, 8);
        String[] admitting = componentsAt(pv1, 17);
        return new Encounter(
                value(pv1, 19),
                value(pv1, 2),
                value(pv1, 4),
                location[0], location[1], location[2], location[3],
                textOf(componentsAt(pv1, 10)),
                textOf(componentsAt(pv1, 14)),
                value(pv1, 18),
                textOf(componentsAt(pv1, 20)),
                attending[0], personName(attending[1], attending[2]),
                referring[0], personName(referring[1], referring[2]),
                admitting[0], personName(admitting[1], admitting[2]),
                textOf(componentsAt(pv1, 36)),
                Hl7Dates.parseInstant(value(pv1, 44)),
                Hl7Dates.parseInstant(value(pv1, 45)),
                pv2 == null ? null : textOf(componentsAt(pv2, 3)));
    }

    private List<Contact> mapContacts(Segment[] nk1s) {
        List<Contact> contacts = new ArrayList<>();
        for (Segment nk1 : nk1s) {
            String[] name = componentsAt(nk1, 2);
            String[] relationship = componentsAt(nk1, 3);
            String[] address = componentsAt(nk1, 4);
            contacts.add(new Contact(
                    integer(value(nk1, 1)),
                    personName(name[0], name[1]),
                    relationship[0], relationship[1],
                    value(nk1, 7),
                    address[0], address[1], address[2], address[3], address[4], address[5],
                    phone(nk1, 5), phone(nk1, 6),
                    null));
        }
        return contacts;
    }

    private Guarantor mapGuarantor(Segment gt1) {
        if (gt1 == null) {
            return null;
        }
        String[] name = componentsAt(gt1, 3);
        String[] address = componentsAt(gt1, 5);
        String[] relationship = componentsAt(gt1, 11);
        return new Guarantor(
                integer(value(gt1, 1)),
                value(gt1, 2),
                personName(name[0], name[1]),
                null,
                relationship[0], relationship[1],
                Hl7Dates.parseDate(value(gt1, 8)),
                value(gt1, 9),
                address[0], address[2], address[3], address[4],
                phone(gt1, 6), phone(gt1, 7));
    }

    private List<Coverage> mapCoverages(Segment[] in1s) {
        List<Coverage> coverages = new ArrayList<>();
        for (Segment in1 : in1s) {
            String[] company = componentsAt(in1, 4);
            String[] insured = componentsAt(in1, 16);
            String[] relationship = componentsAt(in1, 17);
            coverages.add(new Coverage(
                    integer(value(in1, 1)),
                    value(in1, 2), textOf(componentsAt(in1, 2)), null,
                    value(in1, 3), company[0],
                    null, null, null, null, null,
                    value(in1, 8), null,
                    value(in1, 36),
                    value(in1, 49),
                    personName(insured[0], insured[1]),
                    relationship[0], relationship[1],
                    Hl7Dates.parseDate(value(in1, 18)),
                    Hl7Dates.parseDate(value(in1, 12)),
                    Hl7Dates.parseDate(value(in1, 13)),
                    integer(value(in1, 22))));
        }
        return coverages;
    }

    private List<Diagnosis> mapDiagnoses(Segment[] dg1s) {
        List<Diagnosis> diagnoses = new ArrayList<>();
        for (Segment dg1 : dg1s) {
            String[] code = componentsAt(dg1, 3);
            diagnoses.add(new Diagnosis(
                    integer(value(dg1, 1)),
                    code[0], code[1], code[2],
                    textOf(componentsAt(dg1, 6)),
                    integer(value(dg1, 15)),
                    Hl7Dates.parseInstant(value(dg1, 5)),
                    null));
        }
        return diagnoses;
    }

    private List<Procedure> mapProcedures(Segment[] pr1s) {
        List<Procedure> procedures = new ArrayList<>();
        for (Segment pr1 : pr1s) {
            String[] code = componentsAt(pr1, 3);
            String[] surgeon = componentsAt(pr1, 10);
            procedures.add(new Procedure(
                    integer(value(pr1, 1)),
                    code[0], code[1], code[2], code[2],
                    List.of(),
                    Hl7Dates.parseInstant(value(pr1, 5)),
                    integer(value(pr1, 6)),
                    surgeon[0], personName(surgeon[1], surgeon[2]),
                    null,
                    integer(value(pr1, 4))));
        }
        return procedures;
    }

    private List<Charge> mapCharges(Segment[] ft1s, List<Diagnosis> diagnoses) {
        List<Charge> charges = new ArrayList<>();
        for (Segment ft1 : ft1s) {
            String[] transactionCode = componentsAt(ft1, 7);
            charges.add(new Charge(
                    integer(value(ft1, 1)),
                    value(ft1, 2),
                    value(ft1, 6),
                    Hl7Dates.parseInstant(value(ft1, 4)),
                    Hl7Dates.parseInstant(value(ft1, 24)),
                    transactionCode[0], transactionCode[1],
                    transactionCode[0], transactionCode[1], "CPT",
                    List.of(),
                    decimal(value(ft1, 10)),
                    decimal(value(ft1, 11)),
                    decimal(value(ft1, 12)),
                    value(ft1, 21),
                    diagnosisPointers(ft1, diagnoses),
                    value(ft1, 23),
                    value(ft1, 28)));
        }
        return charges;
    }

    private List<String> diagnosisPointers(Segment ft1, List<Diagnosis> diagnoses) {
        List<String> codes = new ArrayList<>();
        for (int rep = 0; rep < 4; rep++) {
            String pointer = repValue(ft1, 19, rep);
            if (pointer == null) {
                continue;
            }
            try {
                int setId = Integer.parseInt(pointer.trim());
                diagnoses.stream().filter(d -> d.setId() != null && d.setId() == setId)
                        .map(Diagnosis::code).filter(c -> c != null).forEach(codes::add);
            } catch (NumberFormatException ignored) {
                // FT1-19 is occasionally sent as a bare code rather than a DG1 set-id pointer.
                codes.add(pointer.trim());
            }
        }
        return codes;
    }

    private List<Allergy> mapAllergies(Segment[] al1s) {
        List<Allergy> allergies = new ArrayList<>();
        for (Segment al1 : al1s) {
            String[] code = componentsAt(al1, 3);
            String reaction = value(al1, 5);
            allergies.add(new Allergy(
                    integer(value(al1, 1)),
                    value(al1, 2),
                    code[0], code[1],
                    value(al1, 4),
                    reaction == null ? List.of() : List.of(reaction),
                    Hl7Dates.parseDate(value(al1, 6))));
        }
        return allergies;
    }

    private List<Observation> mapObservations(Segment[] obxs) {
        List<Observation> observations = new ArrayList<>();
        for (Segment obx : obxs) {
            String[] code = componentsAt(obx, 3);
            observations.add(new Observation(
                    integer(value(obx, 1)),
                    value(obx, 2),
                    code[0], code[1], code[2],
                    value(obx, 5),
                    value(obx, 6),
                    value(obx, 7),
                    value(obx, 8),
                    value(obx, 11),
                    Hl7Dates.parseInstant(value(obx, 14))));
        }
        return observations;
    }

    private String eventType(Message message) throws HL7Exception {
        Terser terser = new Terser(message);
        String messageCode = terser.get("/MSH-9-1");
        String triggerEvent = terser.get("/MSH-9-2");
        String key = (messageCode == null ? "" : messageCode) + "^" + (triggerEvent == null ? "" : triggerEvent);
        return EVENT_TYPE_BY_TRIGGER.getOrDefault(key, key);
    }

    private String controlId(Message message) throws HL7Exception {
        return new Terser(message).get("/MSH-10");
    }

    private Instant occurredAt(Message message, Encounter encounter) throws HL7Exception {
        Instant eventTime = Hl7Dates.parseInstant(new Terser(message).get("/MSH-7"));
        if (eventTime != null) {
            return eventTime;
        }
        if (encounter != null && encounter.admitAt() != null) {
            return encounter.admitAt();
        }
        return encounter != null && encounter.dischargeAt() != null ? encounter.dischargeAt() : null;
    }

    private static String mrn(Segment pid) {
        String firstIdentifier = null;
        for (int rep = 0; rep < repetitionCount(pid, 3); rep++) {
            String id = repValue(pid, 3, rep, 1);
            if (id == null) {
                continue;
            }
            String typeCode = repValue(pid, 3, rep, 5);
            if ("MR".equalsIgnoreCase(typeCode)) {
                return id;
            }
            if (firstIdentifier == null) {
                firstIdentifier = id;
            }
        }
        return firstIdentifier;
    }

    private static int repetitionCount(Segment segment, int field) {
        if (segment == null) {
            return 0;
        }
        try {
            return segment.getField(field).length;
        } catch (HL7Exception e) {
            return 0;
        }
    }

    private static Segment[] allSegments(Message message, String name) {
        try {
            Structure[] structures = message.getAll(name);
            Segment[] segments = new Segment[structures.length];
            for (int i = 0; i < structures.length; i++) {
                segments[i] = (Segment) structures[i];
            }
            return segments;
        } catch (HL7Exception e) {
            return new Segment[0];
        }
    }

    private static Segment firstSegment(Segment[] segments) {
        return segments.length == 0 ? null : segments[0];
    }

    private static Segment optionalSegment(Terser terser, String path) {
        try {
            return terser.getSegment(path);
        } catch (HL7Exception e) {
            return null;
        }
    }

    private static String value(Segment segment, int field) {
        if (segment == null) {
            return null;
        }
        try {
            String v = Terser.get(segment, field, 0, 1, 1);
            return (v == null || v.isBlank()) ? null : v.trim();
        } catch (HL7Exception e) {
            return null;
        }
    }

    private static String repValue(Segment segment, int field, int rep) {
        return repValue(segment, field, rep, 1);
    }

    private static String repValue(Segment segment, int field, int rep, int component) {
        if (segment == null) {
            return null;
        }
        try {
            String v = Terser.get(segment, field, rep, component, 1);
            return (v == null || v.isBlank()) ? null : v.trim();
        } catch (HL7Exception e) {
            return null;
        }
    }

    /** Components 1-6 of the given field, blank-padded; null components are left out of the array as null. */
    private static String[] componentsAt(Segment segment, int field) {
        String[] result = new String[6];
        for (int c = 0; c < 6; c++) {
            result[c] = component(segment, field, c + 1);
        }
        return result;
    }

    private static String component(Segment segment, int field, int component) {
        if (segment == null) {
            return null;
        }
        try {
            String v = Terser.get(segment, field, 0, component, 1);
            return (v == null || v.isBlank()) ? null : v.trim();
        } catch (HL7Exception e) {
            return null;
        }
    }

    private static String phone(Segment segment, int field) {
        String composite = component(segment, field, 1);
        if (composite != null) {
            return composite;
        }
        String area = component(segment, field, 6);
        String local = component(segment, field, 7);
        if (area == null && local == null) {
            return null;
        }
        return (area == null ? "" : area) + (local == null ? "" : local);
    }

    /** XPN order is family, given; XCN doctor fields are id, family, given - callers pass family/given directly. */
    private static String personName(String family, String given) {
        if (family == null && given == null) {
            return null;
        }
        if (given == null) {
            return family;
        }
        return family == null ? given : given + " " + family;
    }

    private static String textOf(String[] components) {
        return components[1] != null ? components[1] : components[0];
    }

    private static Integer integer(String value) {
        if (value == null) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static java.math.BigDecimal decimal(String value) {
        if (value == null) {
            return null;
        }
        try {
            return new java.math.BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String last4(String ssn) {
        if (ssn == null) {
            return null;
        }
        String digits = ssn.replaceAll("\\D", "");
        return digits.length() >= 4 ? digits.substring(digits.length() - 4) : (digits.isEmpty() ? null : digits);
    }

    private static Map<String, String> buildTriggerMap() {
        Map<String, String> map = new HashMap<>();
        map.put("ADT^A01", KnownEventTypes.PATIENT_ADMITTED);
        map.put("ADT^A04", KnownEventTypes.PATIENT_REGISTERED);
        map.put("ADT^A28", KnownEventTypes.PATIENT_REGISTERED);
        map.put("ADT^A02", KnownEventTypes.PATIENT_TRANSFERRED);
        map.put("ADT^A03", KnownEventTypes.PATIENT_DISCHARGED);
        map.put("ADT^A08", KnownEventTypes.PATIENT_UPDATED);
        map.put("ADT^A31", KnownEventTypes.PATIENT_UPDATED);
        map.put("ADT^A11", KnownEventTypes.ADMIT_CANCELLED);
        map.put("ADT^A13", KnownEventTypes.DISCHARGE_CANCELLED);
        map.put("ADT^A40", KnownEventTypes.PATIENTS_MERGED);
        map.put("ADT^A39", KnownEventTypes.PATIENTS_MERGED);
        map.put("DFT^P03", KnownEventTypes.CHARGES_POSTED);
        map.put("SIU^S12", KnownEventTypes.APPOINTMENT_BOOKED);
        map.put("ORU^R01", KnownEventTypes.RESULT_REPORTED);
        map.put("MDM^T02", KnownEventTypes.DOCUMENT_RECEIVED);
        return map;
    }
}
