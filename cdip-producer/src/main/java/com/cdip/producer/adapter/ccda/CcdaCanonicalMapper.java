package com.cdip.producer.adapter.ccda;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;

import org.w3c.dom.Document;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.common.event.Source;
import com.cdip.common.event.SourceFormat;
import com.cdip.common.event.body.Allergy;
import com.cdip.common.event.body.Body;
import com.cdip.common.event.body.Diagnosis;
import com.cdip.common.event.body.Encounter;
import com.cdip.common.event.body.Observation;
import com.cdip.common.event.body.Patient;
import com.cdip.common.event.body.Procedure;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.hl7.Hl7Dates;

/**
 * Maps a C-CDA document's {@code recordTarget}, {@code encompassingEncounter} and the Problem,
 * Allergies, Procedures and Results sections into a canonical event; one document is one event.
 * Guarantor/coverage/contacts are out of scope for this phase - the Payers and Patient Contact
 * sections are template-heavy enough to warrant their own pass later, and no fixture in this
 * phase exercises them.
 */
final class CcdaCanonicalMapper {

    private static final String PROBLEM_SECTION = "2.16.840.1.113883.10.20.22.2.5.1";
    private static final String ALLERGY_SECTION = "2.16.840.1.113883.10.20.22.2.6.1";
    private static final String PROCEDURE_SECTION = "2.16.840.1.113883.10.20.22.2.7.1";
    private static final String RESULTS_SECTION = "2.16.840.1.113883.10.20.22.2.3.1";

    CanonicalEvent map(Document document, AdapterContext context, String trackingId, String sourceRecordId)
            throws XPathExpressionException {
        XPath xpath = CcdaXml.xpath();

        Patient patient = mapPatient(document, xpath);
        Encounter encounter = mapEncounter(document, xpath);
        List<Diagnosis> diagnoses = mapDiagnoses(document, xpath);
        List<Allergy> allergies = mapAllergies(document, xpath);
        List<Procedure> procedures = mapProcedures(document, xpath);
        List<Observation> observations = mapObservations(document, xpath);

        Body body = new Body(patient, encounter, List.of(), null, List.of(), diagnoses, procedures, List.of(),
                allergies, observations);

        String eventType = eventType(document, xpath);
        Instant occurredAt = encounter != null && encounter.admitAt() != null ? encounter.admitAt()
                : documentEffectiveTime(document, xpath);
        Source source = new Source(SourceFormat.CCDA, context.feedId(), context.mappingVersion(),
                context.sourceFileId(), sourceRecordId, documentId(document, xpath));

        return new CanonicalEvent(CanonicalEvent.CURRENT_SCHEMA_VERSION, eventType, trackingId, context.tenantId(),
                context.facilityId(), source, occurredAt, context.receivedAt(), null, null, body);
    }

    private Patient mapPatient(Document doc, XPath xpath) throws XPathExpressionException {
        String base = "/hl7:ClinicalDocument/hl7:recordTarget/hl7:patientRole";
        String mrn = text(doc, xpath, base + "/hl7:id[1]/@extension");
        String family = text(doc, xpath, base + "/hl7:patient/hl7:name[1]/hl7:family");
        String given = text(doc, xpath, base + "/hl7:patient/hl7:name[1]/hl7:given[1]");
        String sex = sexCode(text(doc, xpath, base + "/hl7:patient/hl7:administrativeGenderCode/@code"));
        String birthTime = text(doc, xpath, base + "/hl7:patient/hl7:birthTime/@value");
        return new Patient(
                mrn, null, null, family, given, null, null, null, null,
                Hl7Dates.parseDate(birthTime), sex, null, null, null, null, null, null, null,
                text(doc, xpath, base + "/hl7:addr[1]/hl7:streetAddressLine[1]"), null,
                text(doc, xpath, base + "/hl7:addr[1]/hl7:city"),
                text(doc, xpath, base + "/hl7:addr[1]/hl7:state"),
                text(doc, xpath, base + "/hl7:addr[1]/hl7:postalCode"),
                text(doc, xpath, base + "/hl7:addr[1]/hl7:country"),
                null,
                text(doc, xpath, base + "/hl7:telecom[starts-with(@value,'tel:')][1]/@value"),
                null, null, null, null, null);
    }

    private Encounter mapEncounter(Document doc, XPath xpath) throws XPathExpressionException {
        String base = "/hl7:ClinicalDocument/hl7:componentOf/hl7:encompassingEncounter";
        if (((NodeList) xpath.evaluate(base, doc, XPathConstants.NODESET)).getLength() == 0) {
            return null;
        }
        return new Encounter(
                text(doc, xpath, base + "/hl7:id[1]/@extension"),
                text(doc, xpath, base + "/hl7:code/@code"),
                null,
                text(doc, xpath, base + "/hl7:location/hl7:healthCareFacility/hl7:code/@displayName"),
                null, null,
                text(doc, xpath, base + "/hl7:location/hl7:healthCareFacility/hl7:serviceProviderOrganization/hl7:name"),
                null, null, null, null,
                text(doc, xpath, base + "/hl7:responsibleParty/hl7:assignedEntity/hl7:id[1]/@extension"),
                personName(
                        text(doc, xpath, base + "/hl7:responsibleParty/hl7:assignedEntity/hl7:assignedPerson/hl7:name/hl7:given[1]"),
                        text(doc, xpath, base + "/hl7:responsibleParty/hl7:assignedEntity/hl7:assignedPerson/hl7:name/hl7:family")),
                null, null, null, null,
                text(doc, xpath, base + "/hl7:dischargeDispositionCode/@code"),
                Hl7Dates.parseInstant(text(doc, xpath, base + "/hl7:effectiveTime/hl7:low/@value")),
                Hl7Dates.parseInstant(text(doc, xpath, base + "/hl7:effectiveTime/hl7:high/@value")),
                null);
    }

    private List<Diagnosis> mapDiagnoses(Document doc, XPath xpath) throws XPathExpressionException {
        List<Diagnosis> diagnoses = new ArrayList<>();
        for (Node entry : sectionEntries(doc, xpath, PROBLEM_SECTION)) {
            String code = text(entry, xpath, ".//hl7:observation/hl7:value/@code");
            if (code == null) {
                continue;
            }
            diagnoses.add(new Diagnosis(
                    null, code,
                    text(entry, xpath, ".//hl7:observation/hl7:value/@displayName"),
                    text(entry, xpath, ".//hl7:observation/hl7:value/@codeSystemName"),
                    null, null,
                    Hl7Dates.parseInstant(text(entry, xpath, ".//hl7:observation/hl7:effectiveTime/hl7:low/@value")),
                    null));
        }
        return diagnoses;
    }

    private List<Allergy> mapAllergies(Document doc, XPath xpath) throws XPathExpressionException {
        List<Allergy> allergies = new ArrayList<>();
        for (Node entry : sectionEntries(doc, xpath, ALLERGY_SECTION)) {
            String code = text(entry, xpath, ".//hl7:participantRole/hl7:playingEntity/hl7:code/@code");
            if (code == null) {
                continue;
            }
            String reaction = text(entry, xpath, ".//hl7:entryRelationship/hl7:observation/hl7:value/@displayName");
            allergies.add(new Allergy(
                    null, null, code,
                    text(entry, xpath, ".//hl7:participantRole/hl7:playingEntity/hl7:code/@displayName"),
                    null,
                    reaction == null ? List.of() : List.of(reaction),
                    Hl7Dates.parseDate(text(entry, xpath, ".//hl7:effectiveTime/hl7:low/@value"))));
        }
        return allergies;
    }

    private List<Procedure> mapProcedures(Document doc, XPath xpath) throws XPathExpressionException {
        List<Procedure> procedures = new ArrayList<>();
        for (Node entry : sectionEntries(doc, xpath, PROCEDURE_SECTION)) {
            String code = text(entry, xpath, ".//hl7:procedure/hl7:code/@code");
            if (code == null) {
                continue;
            }
            procedures.add(new Procedure(
                    null, code,
                    text(entry, xpath, ".//hl7:procedure/hl7:code/@displayName"),
                    text(entry, xpath, ".//hl7:procedure/hl7:code/@codeSystemName"),
                    null, List.of(),
                    Hl7Dates.parseInstant(text(entry, xpath, ".//hl7:procedure/hl7:effectiveTime/@value")),
                    null, null, null, null, null));
        }
        return procedures;
    }

    private List<Observation> mapObservations(Document doc, XPath xpath) throws XPathExpressionException {
        List<Observation> observations = new ArrayList<>();
        for (Node entry : sectionEntries(doc, xpath, RESULTS_SECTION)) {
            String code = text(entry, xpath, ".//hl7:observation/hl7:code/@code");
            if (code == null) {
                continue;
            }
            String value = text(entry, xpath, ".//hl7:observation/hl7:value/@value");
            String displayValue = value != null ? value : text(entry, xpath, ".//hl7:observation/hl7:value/@displayName");
            observations.add(new Observation(
                    null, null, code,
                    text(entry, xpath, ".//hl7:observation/hl7:code/@displayName"),
                    text(entry, xpath, ".//hl7:observation/hl7:code/@codeSystemName"),
                    displayValue,
                    text(entry, xpath, ".//hl7:observation/hl7:value/@unit"),
                    null, null, null,
                    Hl7Dates.parseInstant(text(entry, xpath, ".//hl7:observation/hl7:effectiveTime/@value"))));
        }
        return observations;
    }

    private List<Node> sectionEntries(Document doc, XPath xpath, String templateOid) throws XPathExpressionException {
        String sectionExpr = "//hl7:component/hl7:structuredBody/hl7:component/hl7:section"
                + "[hl7:templateId/@root='" + templateOid + "']/hl7:entry";
        NodeList nodes = (NodeList) xpath.evaluate(sectionExpr, doc, XPathConstants.NODESET);
        List<Node> entries = new ArrayList<>(nodes.getLength());
        for (int i = 0; i < nodes.getLength(); i++) {
            entries.add(nodes.item(i));
        }
        return entries;
    }

    private String eventType(Document doc, XPath xpath) throws XPathExpressionException {
        String docTypeCode = text(doc, xpath, "/hl7:ClinicalDocument/hl7:code/@code");
        if ("18842-5".equals(docTypeCode)) {
            return KnownEventTypes.PATIENT_DISCHARGED;
        }
        return KnownEventTypes.DOCUMENT_RECEIVED;
    }

    private Instant documentEffectiveTime(Document doc, XPath xpath) throws XPathExpressionException {
        return Hl7Dates.parseInstant(text(doc, xpath, "/hl7:ClinicalDocument/hl7:effectiveTime/@value"));
    }

    private String documentId(Document doc, XPath xpath) throws XPathExpressionException {
        return text(doc, xpath, "/hl7:ClinicalDocument/hl7:id/@extension");
    }

    private static String text(Node context, XPath xpath, String expr) throws XPathExpressionException {
        String value = (String) xpath.evaluate(expr, context, XPathConstants.STRING);
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    private static String sexCode(String administrativeGenderCode) {
        if (administrativeGenderCode == null) {
            return null;
        }
        return switch (administrativeGenderCode.toUpperCase(java.util.Locale.ROOT)) {
            case "M" -> "M";
            case "F" -> "F";
            case "UN" -> "O";
            default -> "U";
        };
    }

    private static String personName(String given, String family) {
        if (given == null && family == null) {
            return null;
        }
        return given == null ? family : (family == null ? given : given + " " + family);
    }
}
