package com.cdip.producer.adapter.fhir;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import org.hl7.fhir.r4.model.Address;
import org.hl7.fhir.r4.model.AllergyIntolerance;
import org.hl7.fhir.r4.model.CodeableConcept;
import org.hl7.fhir.r4.model.Condition;
import org.hl7.fhir.r4.model.ContactPoint;
import org.hl7.fhir.r4.model.Coverage;
import org.hl7.fhir.r4.model.Encounter;
import org.hl7.fhir.r4.model.HumanName;
import org.hl7.fhir.r4.model.Identifier;
import org.hl7.fhir.r4.model.Observation;
import org.hl7.fhir.r4.model.Organization;
import org.hl7.fhir.r4.model.Patient;
import org.hl7.fhir.r4.model.Practitioner;
import org.hl7.fhir.r4.model.Procedure;
import org.hl7.fhir.r4.model.Quantity;
import org.hl7.fhir.r4.model.Reference;
import org.hl7.fhir.r4.model.RelatedPerson;
import org.hl7.fhir.r4.model.Resource;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.KnownEventTypes;
import com.cdip.common.event.Source;
import com.cdip.common.event.SourceFormat;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.common.event.body.Allergy;
import com.cdip.common.event.body.Body;
import com.cdip.common.event.body.Contact;
import com.cdip.common.event.body.Diagnosis;

/**
 * Maps the FHIR resources in one file/bundle into a canonical event. One file is one event: a
 * bundle carrying several independent patients/encounters is out of scope for this phase (unlike
 * HL7's ADT^A40, FHIR has no single well-known "this bundle is actually N events" convention to
 * split on), so every {@code Patient} must belong to the same record.
 */
public final class FhirCanonicalMapper {

    public CanonicalEvent map(Resource root, AdapterContext context, String trackingId, String sourceRecordId) {
        FhirResourceIndex index = FhirResourceIndex.of(root);
        List<Patient> patients = index.ofType(Patient.class);
        com.cdip.common.event.body.Patient patient = patients.isEmpty() ? null : mapPatient(patients.get(0));

        List<Encounter> encounters = index.ofType(Encounter.class);
        com.cdip.common.event.body.Encounter encounter = encounters.isEmpty() ? null : mapEncounter(encounters.get(0), index);

        List<Contact> contacts = index.ofType(RelatedPerson.class).stream().map(this::mapContact).toList();
        List<Diagnosis> diagnoses = index.ofType(Condition.class).stream().map(this::mapDiagnosis).toList();
        List<com.cdip.common.event.body.Procedure> procedures = index.ofType(Procedure.class).stream()
                .map(p -> mapProcedure(p, index)).toList();
        List<Allergy> allergies = index.ofType(AllergyIntolerance.class).stream().map(this::mapAllergy).toList();
        List<com.cdip.common.event.body.Observation> observations = index.ofType(Observation.class).stream()
                .map(this::mapObservation).toList();
        List<com.cdip.common.event.body.Coverage> coverages = index.ofType(Coverage.class).stream()
                .map(c -> mapCoverage(c, index)).toList();

        Body body = new Body(patient, encounter, contacts, null, coverages, diagnoses, procedures, List.of(),
                allergies, observations);

        String eventType = eventType(encounters.isEmpty() ? null : encounters.get(0), patients.isEmpty() ? null : patients.get(0));
        Instant occurredAt = encounter != null && encounter.admitAt() != null ? encounter.admitAt()
                : (encounter != null ? encounter.dischargeAt() : null);
        Source source = new Source(SourceFormat.FHIR, context.feedId(), context.mappingVersion(),
                context.sourceFileId(), sourceRecordId, patients.isEmpty() ? null : patients.get(0).getIdPart());

        return new CanonicalEvent(CanonicalEvent.CURRENT_SCHEMA_VERSION, eventType, trackingId, context.tenantId(),
                context.facilityId(), source, occurredAt, context.receivedAt(), null, null, body);
    }

    private com.cdip.common.event.body.Patient mapPatient(Patient fhirPatient) {
        HumanName name = fhirPatient.getNameFirstRep();
        Address address = fhirPatient.getAddressFirstRep();
        return new com.cdip.common.event.body.Patient(
                mrn(fhirPatient),
                identifierValue(fhirPatient.getIdentifier(), "AN"),
                null,
                name.getFamily(),
                firstOf(name.getGiven()),
                name.getGiven().size() > 1 ? name.getGiven().get(1).getValue() : null,
                firstOf(name.getPrefix()),
                firstOf(name.getSuffix()),
                null,
                fhirPatient.hasBirthDate() ? birthDate(fhirPatient) : null,
                sexCode(fhirPatient),
                null, null,
                null, null,
                fhirPatient.hasMaritalStatus() ? code(fhirPatient.getMaritalStatus()) : null,
                fhirPatient.getCommunication().isEmpty() ? null : text(fhirPatient.getCommunicationFirstRep().getLanguage()),
                null,
                addressLine(address, 0), addressLine(address, 1), address.getCity(), address.getState(),
                address.getPostalCode(), address.getCountry(),
                address.getDistrict(),
                telecom(fhirPatient.getTelecom(), ContactPoint.ContactPointSystem.PHONE, ContactPoint.ContactPointUse.HOME),
                telecom(fhirPatient.getTelecom(), ContactPoint.ContactPointSystem.PHONE, ContactPoint.ContactPointUse.WORK),
                telecom(fhirPatient.getTelecom(), ContactPoint.ContactPointSystem.EMAIL, null),
                null,
                fhirPatient.hasDeceasedDateTimeType() ? fhirPatient.getDeceasedDateTimeType().getValue().toInstant() : null,
                fhirPatient.hasDeceasedBooleanType() && fhirPatient.getDeceasedBooleanType().getValue() ? "Y" : null);
    }

    private com.cdip.common.event.body.Encounter mapEncounter(Encounter fhirEncounter, FhirResourceIndex index) {
        Reference attending = participant(fhirEncounter, "ATND");
        Reference referring = participant(fhirEncounter, "REF");
        Reference admitting = participant(fhirEncounter, "ADM");
        var hospitalization = fhirEncounter.getHospitalization();
        return new com.cdip.common.event.body.Encounter(
                visitNumber(fhirEncounter),
                fhirEncounter.hasClass_() ? fhirEncounter.getClass_().getCode() : null,
                fhirEncounter.getType().isEmpty() ? null : code(fhirEncounter.getTypeFirstRep()),
                fhirEncounter.getLocationFirstRep().hasLocation()
                        ? displayName(fhirEncounter.getLocationFirstRep().getLocation(), index) : null,
                null, null, null,
                fhirEncounter.hasServiceType() ? text(fhirEncounter.getServiceType()) : null,
                hospitalization.hasAdmitSource() ? code(hospitalization.getAdmitSource()) : null,
                null,
                null,
                idPart(attending), displayName(attending, index),
                idPart(referring), displayName(referring, index),
                idPart(admitting), displayName(admitting, index),
                hospitalization.hasDischargeDisposition() ? code(hospitalization.getDischargeDisposition()) : null,
                fhirEncounter.getPeriod().hasStart() ? fhirEncounter.getPeriod().getStart().toInstant() : null,
                fhirEncounter.getPeriod().hasEnd() ? fhirEncounter.getPeriod().getEnd().toInstant() : null,
                fhirEncounter.getReasonCode().isEmpty() ? null : text(fhirEncounter.getReasonCodeFirstRep()));
    }

    private Contact mapContact(RelatedPerson relatedPerson) {
        HumanName name = relatedPerson.getNameFirstRep();
        Address address = relatedPerson.getAddressFirstRep();
        CodeableConcept relationship = relatedPerson.getRelationshipFirstRep();
        return new Contact(
                null,
                name.getFamily() == null && name.getGiven().isEmpty() ? null : personName(name),
                code(relationship), text(relationship),
                null,
                addressLine(address, 0), addressLine(address, 1), address.getCity(), address.getState(),
                address.getPostalCode(), address.getCountry(),
                telecom(relatedPerson.getTelecom(), ContactPoint.ContactPointSystem.PHONE, ContactPoint.ContactPointUse.HOME),
                telecom(relatedPerson.getTelecom(), ContactPoint.ContactPointSystem.PHONE, ContactPoint.ContactPointUse.WORK),
                telecom(relatedPerson.getTelecom(), ContactPoint.ContactPointSystem.EMAIL, null));
    }

    private Diagnosis mapDiagnosis(Condition condition) {
        return new Diagnosis(
                null,
                code(condition.getCode()), text(condition.getCode()), system(condition.getCode()),
                condition.getCategoryFirstRep().isEmpty() ? null : code(condition.getCategoryFirstRep()),
                null,
                condition.hasRecordedDate() ? condition.getRecordedDate().toInstant()
                        : (condition.hasOnsetDateTimeType() ? condition.getOnsetDateTimeType().getValue().toInstant() : null),
                null);
    }

    private com.cdip.common.event.body.Procedure mapProcedure(Procedure procedure, FhirResourceIndex index) {
        Reference performer = procedure.getPerformerFirstRep().hasActor() ? procedure.getPerformerFirstRep().getActor() : null;
        return new com.cdip.common.event.body.Procedure(
                null,
                code(procedure.getCode()), text(procedure.getCode()), system(procedure.getCode()), system(procedure.getCode()),
                List.of(),
                procedure.hasPerformedDateTimeType() ? procedure.getPerformedDateTimeType().getValue().toInstant() : null,
                null,
                idPart(performer), displayName(performer, index),
                null, null);
    }

    private Allergy mapAllergy(AllergyIntolerance allergyIntolerance) {
        List<String> reactions = new ArrayList<>();
        for (var reaction : allergyIntolerance.getReaction()) {
            for (CodeableConcept manifestation : reaction.getManifestation()) {
                reactions.add(text(manifestation));
            }
        }
        return new Allergy(
                null,
                allergyIntolerance.hasType() ? allergyIntolerance.getType().toCode() : null,
                code(allergyIntolerance.getCode()), text(allergyIntolerance.getCode()),
                allergyIntolerance.hasCriticality() ? allergyIntolerance.getCriticality().toCode() : null,
                reactions,
                allergyIntolerance.hasRecordedDate() ? toLocalDate(allergyIntolerance.getRecordedDate()) : null);
    }

    private com.cdip.common.event.body.Observation mapObservation(Observation observation) {
        String value = null;
        String units = null;
        if (observation.hasValueQuantity()) {
            Quantity quantity = observation.getValueQuantity();
            value = quantity.getValue() == null ? null : quantity.getValue().toPlainString();
            units = quantity.getUnit();
        } else if (observation.hasValueStringType()) {
            value = observation.getValueStringType().getValue();
        } else if (observation.hasValueCodeableConcept()) {
            value = text(observation.getValueCodeableConcept());
        }
        return new com.cdip.common.event.body.Observation(
                null,
                observation.hasValueQuantity() ? "NM" : "ST",
                code(observation.getCode()), text(observation.getCode()), system(observation.getCode()),
                value, units,
                observation.getReferenceRange().isEmpty() ? null : observation.getReferenceRangeFirstRep().getText(),
                observation.getInterpretation().isEmpty() ? null : code(observation.getInterpretationFirstRep()),
                observation.hasStatus() ? observation.getStatus().toCode() : null,
                observation.hasEffectiveDateTimeType() ? observation.getEffectiveDateTimeType().getValue().toInstant() : null);
    }

    private com.cdip.common.event.body.Coverage mapCoverage(Coverage coverage, FhirResourceIndex index) {
        Reference payor = coverage.getPayor().isEmpty() ? null : coverage.getPayor().get(0);
        Resource payorResource = payor == null ? null : index.resolve(payor);
        String companyName = payorResource instanceof Organization org ? org.getName()
                : (payor == null ? null : payor.getDisplay());
        return new com.cdip.common.event.body.Coverage(
                null,
                coverage.getClass_().isEmpty() ? null : coverage.getClass_().get(0).getValue(),
                coverage.getClass_().isEmpty() ? null : coverage.getClass_().get(0).getName(),
                coverage.hasType() ? code(coverage.getType()) : null,
                idPart(payor), companyName,
                null, null, null, null, null,
                null, null,
                null,
                coverage.getSubscriberId(),
                null,
                coverage.hasRelationship() ? code(coverage.getRelationship()) : null,
                coverage.hasRelationship() ? text(coverage.getRelationship()) : null,
                null,
                coverage.getPeriod().hasStart() ? toLocalDate(coverage.getPeriod().getStart()) : null,
                coverage.getPeriod().hasEnd() ? toLocalDate(coverage.getPeriod().getEnd()) : null,
                coverage.hasOrder() ? coverage.getOrder() : null);
    }

    private String eventType(Encounter encounter, Patient patient) {
        if (encounter != null) {
            return switch (encounter.getStatus()) {
                case INPROGRESS, ARRIVED, TRIAGED, ONLEAVE -> KnownEventTypes.PATIENT_ADMITTED;
                case FINISHED -> KnownEventTypes.PATIENT_DISCHARGED;
                case CANCELLED -> KnownEventTypes.ADMIT_CANCELLED;
                default -> KnownEventTypes.PATIENT_UPDATED;
            };
        }
        return patient != null ? KnownEventTypes.PATIENT_REGISTERED : KnownEventTypes.DOCUMENT_RECEIVED;
    }

    private static String mrn(Patient patient) {
        String mr = identifierValue(patient.getIdentifier(), "MR");
        return mr != null ? mr : (patient.getIdentifier().isEmpty() ? null : patient.getIdentifier().get(0).getValue());
    }

    private static String identifierValue(List<Identifier> identifiers, String typeCode) {
        for (Identifier identifier : identifiers) {
            if (identifier.hasType() && code(identifier.getType()) != null
                    && code(identifier.getType()).equalsIgnoreCase(typeCode)) {
                return identifier.getValue();
            }
        }
        return null;
    }

    private static Reference participant(Encounter encounter, String roleCode) {
        for (Encounter.EncounterParticipantComponent participant : encounter.getParticipant()) {
            for (CodeableConcept type : participant.getType()) {
                if (roleCode.equalsIgnoreCase(code(type)) && participant.hasIndividual()) {
                    return participant.getIndividual();
                }
            }
        }
        return null;
    }

    private static String visitNumber(Encounter encounter) {
        if (!encounter.getIdentifier().isEmpty()) {
            return encounter.getIdentifier().get(0).getValue();
        }
        return encounter.getIdPart();
    }

    private static String displayName(Reference reference, FhirResourceIndex index) {
        if (reference == null) {
            return null;
        }
        Resource resolved = index.resolve(reference);
        if (resolved instanceof Practitioner practitioner) {
            return practitioner.getNameFirstRep().isEmpty() ? null : personName(practitioner.getNameFirstRep());
        }
        if (resolved instanceof RelatedPerson relatedPerson) {
            return relatedPerson.getNameFirstRep().isEmpty() ? null : personName(relatedPerson.getNameFirstRep());
        }
        if (resolved instanceof Organization organization) {
            return organization.getName();
        }
        return reference.getDisplay();
    }

    private static String idPart(Reference reference) {
        return reference == null ? null : reference.getReferenceElement().getIdPart();
    }

    private static String personName(HumanName name) {
        String given = firstOf(name.getGiven());
        String family = name.getFamily();
        if (given == null && family == null) {
            return null;
        }
        return given == null ? family : (family == null ? given : given + " " + family);
    }

    private static String firstOf(List<org.hl7.fhir.r4.model.StringType> values) {
        return values.isEmpty() ? null : values.get(0).getValue();
    }

    private static String addressLine(Address address, int index) {
        return address.getLine().size() > index ? address.getLine().get(index).getValue() : null;
    }

    private static String telecom(List<ContactPoint> telecoms, ContactPoint.ContactPointSystem system,
            ContactPoint.ContactPointUse use) {
        for (ContactPoint telecom : telecoms) {
            if (telecom.getSystem() == system && (use == null || telecom.getUse() == use)) {
                return telecom.getValue();
            }
        }
        return null;
    }

    private static String sexCode(Patient patient) {
        if (!patient.hasGender()) {
            return null;
        }
        return switch (patient.getGender()) {
            case MALE -> "M";
            case FEMALE -> "F";
            case OTHER -> "O";
            default -> "U";
        };
    }

    private static String code(CodeableConcept concept) {
        return concept == null || concept.getCoding().isEmpty() ? null : concept.getCodingFirstRep().getCode();
    }

    private static String text(CodeableConcept concept) {
        if (concept == null) {
            return null;
        }
        if (concept.hasText()) {
            return concept.getText();
        }
        return concept.getCoding().isEmpty() ? null : concept.getCodingFirstRep().getDisplay();
    }

    private static String system(CodeableConcept concept) {
        return concept == null || concept.getCoding().isEmpty() ? null : concept.getCodingFirstRep().getSystem();
    }

    private static LocalDate toLocalDate(Date date) {
        return date.toInstant().atZone(ZoneOffset.UTC).toLocalDate();
    }

    /** {@code Patient.birthDate} is a FHIR "date" (no time, no zone); HAPI's {@code getBirthDate()}
     * Date is midnight in the JVM default zone, so converting it via an instant can shift the day.
     * Parsing the element's own ISO text sidesteps that entirely. */
    private static LocalDate birthDate(Patient patient) {
        return LocalDate.parse(patient.getBirthDateElement().getValueAsString());
    }
}
