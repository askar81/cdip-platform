package com.cdip.producer.adapter.tabular;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.List;

import com.cdip.common.event.CanonicalEvent;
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
import com.cdip.producer.adapter.AdapterContext;

/**
 * Builds one canonical event from one row's resolved, transformed field values (section 3,
 * CSV/Excel/fixed-width). A repeating canonical path ({@code charges[].code}) always fills the
 * single element at index 0, since one row is one event in this phase: a feed that needs several
 * charges or diagnoses per event sends one row per item today, which this builder cannot group
 * back together on its own.
 */
public final class CanonicalRowBuilder {

    private final PatientFields patient = new PatientFields();
    private final EncounterFields encounter = new EncounterFields();
    private final GuarantorFields guarantor = new GuarantorFields();
    private final ChargeFields charge = new ChargeFields();
    private final DiagnosisFields diagnosis = new DiagnosisFields();
    private final ProcedureFields procedure = new ProcedureFields();
    private final ContactFields contact = new ContactFields();
    private final CoverageFields coverage = new CoverageFields();
    private final AllergyFields allergy = new AllergyFields();
    private final ObservationFields observation = new ObservationFields();

    private String eventType;
    private String occurredAtRaw;
    private boolean hasEncounter;
    private boolean hasGuarantor;
    private boolean hasCharge;
    private boolean hasDiagnosis;
    private boolean hasProcedure;
    private boolean hasContact;
    private boolean hasCoverage;
    private boolean hasAllergy;
    private boolean hasObservation;

    /** @return null if {@code canonicalPath}'s root is not recognised (silently ignored) */
    public String set(String canonicalPath, String value) {
        if (value == null) {
            return null;
        }
        int dot = canonicalPath.indexOf('.');
        String root = dot < 0 ? canonicalPath : canonicalPath.substring(0, dot);
        String field = dot < 0 ? null : canonicalPath.substring(dot + 1);
        String rootName = root.endsWith("[]") ? root.substring(0, root.length() - 2) : root;
        switch (rootName) {
            case "eventType" -> eventType = value;
            case "occurredAt" -> occurredAtRaw = value;
            case "patient" -> patient.set(field, value);
            case "encounter" -> { hasEncounter = true; encounter.set(field, value); }
            case "guarantor" -> { hasGuarantor = true; guarantor.set(field, value); }
            case "charges" -> { hasCharge = true; charge.set(field, value); }
            case "diagnoses" -> { hasDiagnosis = true; diagnosis.set(field, value); }
            case "procedures" -> { hasProcedure = true; procedure.set(field, value); }
            case "contacts" -> { hasContact = true; contact.set(field, value); }
            case "coverages" -> { hasCoverage = true; coverage.set(field, value); }
            case "allergies" -> { hasAllergy = true; allergy.set(field, value); }
            case "observations" -> { hasObservation = true; observation.set(field, value); }
            default -> {
                return null;
            }
        }
        return rootName;
    }

    public CanonicalEvent build(SourceFormat format, AdapterContext context, String trackingId, String recordRef) {
        Body body = new Body(
                patient.build(),
                hasEncounter ? encounter.build() : null,
                hasContact ? List.of(contact.build()) : List.of(),
                hasGuarantor ? guarantor.build() : null,
                hasCoverage ? List.of(coverage.build()) : List.of(),
                hasDiagnosis ? List.of(diagnosis.build()) : List.of(),
                hasProcedure ? List.of(procedure.build()) : List.of(),
                hasCharge ? List.of(charge.build()) : List.of(),
                hasAllergy ? List.of(allergy.build()) : List.of(),
                hasObservation ? List.of(observation.build()) : List.of());

        String resolvedEventType = eventType != null ? eventType : context.fixedEventType();
        Instant occurredAt = parseInstant(occurredAtRaw);
        Source source = new Source(format, context.feedId(), context.mappingVersion(),
                context.sourceFileId(), recordRef, recordRef);

        return new CanonicalEvent(CanonicalEvent.CURRENT_SCHEMA_VERSION, resolvedEventType, trackingId,
                context.tenantId(), context.facilityId(), source, occurredAt, context.receivedAt(), null, null, body);
    }

    static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    static Instant parseInstant(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        try {
            return Instant.parse(trimmed);
        } catch (DateTimeParseException ignored) {
            // fall through
        }
        try {
            return LocalDateTime.parse(trimmed).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException ignored) {
            // fall through
        }
        LocalDate date = parseDate(trimmed);
        return date == null ? null : date.atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    static BigDecimal parseDecimal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Integer parseInteger(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static List<String> parseList(String value) {
        if (value == null || value.isBlank()) {
            return List.of();
        }
        return List.of(value.split("\\s*[;,]\\s*"));
    }

    private static final class PatientFields {
        String mrn, accountNumber, priorMrn, familyName, givenName, middleName, namePrefix, nameSuffix,
                motherMaidenName, sex, raceCode, raceText, ethnicityCode, ethnicityText, maritalStatus,
                primaryLanguage, religion, addressLine1, addressLine2, city, state, postalCode, country, county,
                homePhone, businessPhone, email, ssnLast4, deathIndicator;
        LocalDate dateOfBirth;
        Instant deathAt;

        void set(String field, String value) {
            switch (field) {
                case "mrn" -> mrn = value;
                case "accountNumber" -> accountNumber = value;
                case "priorMrn" -> priorMrn = value;
                case "familyName" -> familyName = value;
                case "givenName" -> givenName = value;
                case "middleName" -> middleName = value;
                case "namePrefix" -> namePrefix = value;
                case "nameSuffix" -> nameSuffix = value;
                case "motherMaidenName" -> motherMaidenName = value;
                case "dateOfBirth" -> dateOfBirth = parseDate(value);
                case "sex" -> sex = value;
                case "raceCode" -> raceCode = value;
                case "raceText" -> raceText = value;
                case "ethnicityCode" -> ethnicityCode = value;
                case "ethnicityText" -> ethnicityText = value;
                case "maritalStatus" -> maritalStatus = value;
                case "primaryLanguage" -> primaryLanguage = value;
                case "religion" -> religion = value;
                case "addressLine1" -> addressLine1 = value;
                case "addressLine2" -> addressLine2 = value;
                case "city" -> city = value;
                case "state" -> state = value;
                case "postalCode" -> postalCode = value;
                case "country" -> country = value;
                case "county" -> county = value;
                case "homePhone" -> homePhone = value;
                case "businessPhone" -> businessPhone = value;
                case "email" -> email = value;
                case "ssnLast4" -> ssnLast4 = value;
                case "deathAt" -> deathAt = parseInstant(value);
                case "deathIndicator" -> deathIndicator = value;
                default -> { }
            }
        }

        Patient build() {
            return new Patient(mrn, accountNumber, priorMrn, familyName, givenName, middleName, namePrefix,
                    nameSuffix, motherMaidenName, dateOfBirth, sex, raceCode, raceText, ethnicityCode, ethnicityText,
                    maritalStatus, primaryLanguage, religion, addressLine1, addressLine2, city, state, postalCode,
                    country, county, homePhone, businessPhone, email, ssnLast4, deathAt, deathIndicator);
        }
    }

    private static final class EncounterFields {
        String visitNumber, patientClass, admissionType, pointOfCare, room, bed, facility, hospitalService,
                admitSource, patientType, financialClass, attendingDoctorId, attendingDoctorName,
                referringDoctorId, referringDoctorName, admittingDoctorId, admittingDoctorName,
                dischargeDisposition, admitReason;
        Instant admitAt, dischargeAt;

        void set(String field, String value) {
            switch (field) {
                case "visitNumber" -> visitNumber = value;
                case "patientClass" -> patientClass = value;
                case "admissionType" -> admissionType = value;
                case "pointOfCare" -> pointOfCare = value;
                case "room" -> room = value;
                case "bed" -> bed = value;
                case "facility" -> facility = value;
                case "hospitalService" -> hospitalService = value;
                case "admitSource" -> admitSource = value;
                case "patientType" -> patientType = value;
                case "financialClass" -> financialClass = value;
                case "attendingDoctorId" -> attendingDoctorId = value;
                case "attendingDoctorName" -> attendingDoctorName = value;
                case "referringDoctorId" -> referringDoctorId = value;
                case "referringDoctorName" -> referringDoctorName = value;
                case "admittingDoctorId" -> admittingDoctorId = value;
                case "admittingDoctorName" -> admittingDoctorName = value;
                case "dischargeDisposition" -> dischargeDisposition = value;
                case "admitAt" -> admitAt = parseInstant(value);
                case "dischargeAt" -> dischargeAt = parseInstant(value);
                case "admitReason" -> admitReason = value;
                default -> { }
            }
        }

        Encounter build() {
            return new Encounter(visitNumber, patientClass, admissionType, pointOfCare, room, bed, facility,
                    hospitalService, admitSource, patientType, financialClass, attendingDoctorId,
                    attendingDoctorName, referringDoctorId, referringDoctorName, admittingDoctorId,
                    admittingDoctorName, dischargeDisposition, admitAt, dischargeAt, admitReason);
        }
    }

    private static final class GuarantorFields {
        String guarantorNumber, name, guarantorType, relationshipCode, relationshipText, sex, addressLine1,
                city, state, postalCode, homePhone, businessPhone;
        LocalDate dateOfBirth;

        void set(String field, String value) {
            switch (field) {
                case "guarantorNumber" -> guarantorNumber = value;
                case "name" -> name = value;
                case "guarantorType" -> guarantorType = value;
                case "relationshipCode" -> relationshipCode = value;
                case "relationshipText" -> relationshipText = value;
                case "dateOfBirth" -> dateOfBirth = parseDate(value);
                case "sex" -> sex = value;
                case "addressLine1" -> addressLine1 = value;
                case "city" -> city = value;
                case "state" -> state = value;
                case "postalCode" -> postalCode = value;
                case "homePhone" -> homePhone = value;
                case "businessPhone" -> businessPhone = value;
                default -> { }
            }
        }

        Guarantor build() {
            return new Guarantor(null, guarantorNumber, name, guarantorType, relationshipCode, relationshipText,
                    dateOfBirth, sex, addressLine1, city, state, postalCode, homePhone, businessPhone);
        }
    }

    private static final class ChargeFields {
        String transactionId, transactionType, transactionCode, transactionDescription, code, description,
                codeType, departmentCode, performedBy, orderedBy;
        Instant serviceDate, postingDate;
        BigDecimal quantity, amount, unitAmount;
        List<String> diagnosisCodes = List.of();

        void set(String field, String value) {
            switch (field) {
                case "transactionId" -> transactionId = value;
                case "transactionType" -> transactionType = value;
                case "serviceDate" -> serviceDate = parseInstant(value);
                case "postingDate" -> postingDate = parseInstant(value);
                case "transactionCode" -> transactionCode = value;
                case "transactionDescription" -> transactionDescription = value;
                case "code" -> code = value;
                case "description" -> description = value;
                case "codeType" -> codeType = value;
                case "quantity" -> quantity = parseDecimal(value);
                case "amount" -> amount = parseDecimal(value);
                case "unitAmount" -> unitAmount = parseDecimal(value);
                case "departmentCode" -> departmentCode = value;
                case "diagnosisCodes" -> diagnosisCodes = parseList(value);
                case "performedBy" -> performedBy = value;
                case "orderedBy" -> orderedBy = value;
                default -> { }
            }
        }

        Charge build() {
            return new Charge(null, transactionId, transactionType, serviceDate, postingDate, transactionCode,
                    transactionDescription, code, description, codeType, List.of(), quantity, amount, unitAmount,
                    departmentCode, diagnosisCodes, performedBy, orderedBy);
        }
    }

    private static final class DiagnosisFields {
        String code, description, codingSystem, diagnosisType, clinicianName;
        Instant diagnosedAt;

        void set(String field, String value) {
            switch (field) {
                case "code" -> code = value;
                case "description" -> description = value;
                case "codingSystem" -> codingSystem = value;
                case "diagnosisType" -> diagnosisType = value;
                case "diagnosedAt" -> diagnosedAt = parseInstant(value);
                case "clinicianName" -> clinicianName = value;
                default -> { }
            }
        }

        Diagnosis build() {
            return new Diagnosis(null, code, description, codingSystem, diagnosisType, null, diagnosedAt,
                    clinicianName);
        }
    }

    private static final class ProcedureFields {
        String code, description, codingSystem, codeType, surgeonId, surgeonName, associatedDiagnosisCode;
        Instant performedAt;

        void set(String field, String value) {
            switch (field) {
                case "code" -> code = value;
                case "description" -> description = value;
                case "codingSystem" -> codingSystem = value;
                case "codeType" -> codeType = value;
                case "performedAt" -> performedAt = parseInstant(value);
                case "surgeonId" -> surgeonId = value;
                case "surgeonName" -> surgeonName = value;
                case "associatedDiagnosisCode" -> associatedDiagnosisCode = value;
                default -> { }
            }
        }

        Procedure build() {
            return new Procedure(null, code, description, codingSystem, codeType, List.of(), performedAt, null,
                    surgeonId, surgeonName, associatedDiagnosisCode, null);
        }
    }

    private static final class ContactFields {
        String name, relationshipCode, relationshipText, contactRole, addressLine1, addressLine2, city, state,
                postalCode, country, homePhone, businessPhone, email;

        void set(String field, String value) {
            switch (field) {
                case "name" -> name = value;
                case "relationshipCode" -> relationshipCode = value;
                case "relationshipText" -> relationshipText = value;
                case "contactRole" -> contactRole = value;
                case "addressLine1" -> addressLine1 = value;
                case "addressLine2" -> addressLine2 = value;
                case "city" -> city = value;
                case "state" -> state = value;
                case "postalCode" -> postalCode = value;
                case "country" -> country = value;
                case "homePhone" -> homePhone = value;
                case "businessPhone" -> businessPhone = value;
                case "email" -> email = value;
                default -> { }
            }
        }

        Contact build() {
            return new Contact(null, name, relationshipCode, relationshipText, contactRole, addressLine1,
                    addressLine2, city, state, postalCode, country, homePhone, businessPhone, email);
        }
    }

    private static final class CoverageFields {
        String planId, planName, planType, companyId, companyName, companyAddressLine1, companyCity,
                companyState, companyPostalCode, companyPhone, groupNumber, groupName, policyNumber, memberId,
                insuredName, insuredRelationshipCode, insuredRelationshipText;
        LocalDate insuredDateOfBirth, effectiveDate, expirationDate;
        Integer coordinationPriority;

        void set(String field, String value) {
            switch (field) {
                case "planId" -> planId = value;
                case "planName" -> planName = value;
                case "planType" -> planType = value;
                case "companyId" -> companyId = value;
                case "companyName" -> companyName = value;
                case "companyAddressLine1" -> companyAddressLine1 = value;
                case "companyCity" -> companyCity = value;
                case "companyState" -> companyState = value;
                case "companyPostalCode" -> companyPostalCode = value;
                case "companyPhone" -> companyPhone = value;
                case "groupNumber" -> groupNumber = value;
                case "groupName" -> groupName = value;
                case "policyNumber" -> policyNumber = value;
                case "memberId" -> memberId = value;
                case "insuredName" -> insuredName = value;
                case "insuredRelationshipCode" -> insuredRelationshipCode = value;
                case "insuredRelationshipText" -> insuredRelationshipText = value;
                case "insuredDateOfBirth" -> insuredDateOfBirth = parseDate(value);
                case "effectiveDate" -> effectiveDate = parseDate(value);
                case "expirationDate" -> expirationDate = parseDate(value);
                case "coordinationPriority" -> coordinationPriority = parseInteger(value);
                default -> { }
            }
        }

        Coverage build() {
            return new Coverage(null, planId, planName, planType, companyId, companyName, companyAddressLine1,
                    companyCity, companyState, companyPostalCode, companyPhone, groupNumber, groupName,
                    policyNumber, memberId, insuredName, insuredRelationshipCode, insuredRelationshipText,
                    insuredDateOfBirth, effectiveDate, expirationDate, coordinationPriority);
        }
    }

    private static final class AllergyFields {
        String allergenType, allergenCode, allergenText, severity;
        LocalDate identifiedDate;
        List<String> reactions = List.of();

        void set(String field, String value) {
            switch (field) {
                case "allergenType" -> allergenType = value;
                case "allergenCode" -> allergenCode = value;
                case "allergenText" -> allergenText = value;
                case "severity" -> severity = value;
                case "reactions" -> reactions = parseList(value);
                case "identifiedDate" -> identifiedDate = parseDate(value);
                default -> { }
            }
        }

        Allergy build() {
            return new Allergy(null, allergenType, allergenCode, allergenText, severity, reactions, identifiedDate);
        }
    }

    private static final class ObservationFields {
        String valueType, observationCode, observationText, codingSystem, observationValue, units,
                referenceRange, abnormalFlags, resultStatus;
        Instant observedAt;

        void set(String field, String value) {
            switch (field) {
                case "valueType" -> valueType = value;
                case "observationCode" -> observationCode = value;
                case "observationText" -> observationText = value;
                case "codingSystem" -> codingSystem = value;
                case "observationValue" -> observationValue = value;
                case "units" -> units = value;
                case "referenceRange" -> referenceRange = value;
                case "abnormalFlags" -> abnormalFlags = value;
                case "resultStatus" -> resultStatus = value;
                case "observedAt" -> observedAt = parseInstant(value);
                default -> { }
            }
        }

        Observation build() {
            return new Observation(null, valueType, observationCode, observationText, codingSystem,
                    observationValue, units, referenceRange, abnormalFlags, resultStatus, observedAt);
        }
    }
}
