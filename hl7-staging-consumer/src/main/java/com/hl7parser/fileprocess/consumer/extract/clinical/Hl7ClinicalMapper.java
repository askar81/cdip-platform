package com.hl7parser.fileprocess.consumer.extract.clinical;

import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.codedText;
import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.date;
import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.dateTime;
import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.decimal;
import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.email;
import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.firstNonNull;
import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.integer;
import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.joined;
import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.personName;
import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.phone;
import static com.hl7parser.fileprocess.consumer.extract.clinical.SegmentValues.value;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.hl7parser.fileprocess.consumer.extract.Hl7ExtractionException;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Allergy;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Charge;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Diagnosis;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Guarantor;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Insurance;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Observation;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Patient;
import com.hl7parser.fileprocess.consumer.persistence.Hl7PatientContact;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Procedure;
import com.hl7parser.fileprocess.consumer.persistence.Hl7StagingRecord;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Visit;

import ca.uhn.hl7v2.HL7Exception;
import ca.uhn.hl7v2.model.Message;
import ca.uhn.hl7v2.model.Segment;

/**
 * Maps the clinical and financial segments of a parsed message onto the staging record's child tables.
 * <p>
 * Field numbers follow HL7 v2.5.1 (messages are parsed into the canonical 2.5.1 model). Fields that are
 * missing or malformed are stored as null rather than failing the message; staging keeps the raw HL7 for
 * anything this mapping does not capture.
 */
@Component
public class Hl7ClinicalMapper {

    private static final Logger log = LoggerFactory.getLogger(Hl7ClinicalMapper.class);

    // XCN (doctor) fields carry the ID in component 1, so the name starts one component later than XPN.
    private static final int XPN = 0;
    private static final int XCN = 1;

    public void populate(Hl7StagingRecord record, Message message) {
        List<Segment> segments;
        try {
            segments = SegmentValues.populatedSegments(message);
        } catch (HL7Exception e) {
            throw new Hl7ExtractionException("Message structure cannot be traversed (" + e.getClass().getSimpleName() + ")", e);
        }

        Segment mrg = null;
        Segment pv2 = null;
        for (Segment segment : segments) {
            switch (segment.getName()) {
                case "PID" -> {
                    if (record.getPatient() == null) {
                        record.attachPatient(mapPatient(segment, record.getMrn()));
                    }
                }
                case "PV1" -> {
                    if (record.getVisit() == null) {
                        record.attachVisit(mapVisit(segment));
                    }
                }
                case "MRG" -> mrg = segment;
                case "PV2" -> pv2 = segment;
                case "NK1" -> record.addChild(mapContact(segment));
                case "IN1" -> record.addChild(mapInsurance(segment));
                case "GT1" -> record.addChild(mapGuarantor(segment));
                case "DG1" -> record.addChild(mapDiagnosis(segment));
                case "PR1" -> record.addChild(mapProcedure(segment));
                case "FT1" -> record.addChild(mapCharge(segment));
                case "AL1" -> record.addChild(mapAllergy(segment));
                case "OBX" -> record.addChild(mapObservation(segment));
                default -> {
                    // MSH, EVN, PD1, ROL, Z-segments ... are kept only in raw_hl7_content.
                }
            }
        }

        if (mrg != null && record.getPatient() != null) {
            record.getPatient().setPriorMrn(value(mrg, 1, 1));
        }
        if (pv2 != null && record.getVisit() != null) {
            record.getVisit().setAdmitReason(codedText(pv2, 3));
        }

        log.debug("Mapped control ID {}: {} contact(s), {} insurance(s), {} guarantor(s), {} diagnosis(es), "
                        + "{} procedure(s), {} charge(s), {} allerg(ies), {} observation(s)",
                record.getMessageControlId(), record.getContacts().size(), record.getInsurances().size(),
                record.getGuarantors().size(), record.getDiagnoses().size(), record.getProcedures().size(),
                record.getCharges().size(), record.getAllergies().size(), record.getObservations().size());
    }

    private static Hl7Patient mapPatient(Segment pid, String resolvedMrn) {
        Hl7Patient patient = new Hl7Patient();
        patient.setMrn(resolvedMrn);
        patient.setAccountNumber(value(pid, 18, 1));
        patient.setFamilyName(value(pid, 5, 1));
        patient.setGivenName(value(pid, 5, 2));
        patient.setMiddleName(value(pid, 5, 3));
        patient.setNameSuffix(value(pid, 5, 4));
        patient.setNamePrefix(value(pid, 5, 5));
        patient.setMotherMaidenName(value(pid, 6, 1));
        patient.setDateOfBirth(date(value(pid, 7, 1)));
        patient.setSex(value(pid, 8, 1));
        patient.setRaceCode(value(pid, 10, 1));
        patient.setRaceText(value(pid, 10, 2));
        patient.setEthnicityCode(value(pid, 22, 1));
        patient.setEthnicityText(value(pid, 22, 2));
        patient.setMaritalStatus(codedText(pid, 16));
        patient.setPrimaryLanguage(codedText(pid, 15));
        patient.setReligion(codedText(pid, 17));
        patient.setAddressLine1(value(pid, 11, 1));
        patient.setAddressLine2(value(pid, 11, 2));
        patient.setCity(value(pid, 11, 3));
        patient.setState(value(pid, 11, 4));
        patient.setPostalCode(value(pid, 11, 5));
        patient.setCountry(value(pid, 11, 6));
        patient.setCounty(firstNonNull(value(pid, 12, 1), value(pid, 11, 9)));
        patient.setHomePhone(phone(pid, 13));
        patient.setBusinessPhone(phone(pid, 14));
        patient.setEmail(firstNonNull(email(pid, 13), email(pid, 14)));
        patient.setSsnLast4(lastFourDigits(value(pid, 19, 1)));
        patient.setDeathAt(dateTime(value(pid, 29, 1)));
        patient.setDeathIndicator(value(pid, 30, 1));
        return patient;
    }

    private static Hl7Visit mapVisit(Segment pv1) {
        Hl7Visit visit = new Hl7Visit();
        visit.setPatientClass(value(pv1, 2, 1));
        visit.setPointOfCare(value(pv1, 3, 1));
        visit.setRoom(value(pv1, 3, 2));
        visit.setBed(value(pv1, 3, 3));
        visit.setFacility(value(pv1, 3, 4));
        visit.setAdmissionType(value(pv1, 4, 1));
        visit.setAttendingDoctorId(value(pv1, 7, 1));
        visit.setAttendingDoctorName(personName(pv1, 7, XCN));
        visit.setReferringDoctorId(value(pv1, 8, 1));
        visit.setReferringDoctorName(personName(pv1, 8, XCN));
        visit.setHospitalService(value(pv1, 10, 1));
        visit.setAdmitSource(value(pv1, 14, 1));
        visit.setAdmittingDoctorId(value(pv1, 17, 1));
        visit.setAdmittingDoctorName(personName(pv1, 17, XCN));
        visit.setPatientType(value(pv1, 18, 1));
        visit.setVisitNumber(value(pv1, 19, 1));
        visit.setFinancialClass(value(pv1, 20, 1));
        visit.setDischargeDisposition(value(pv1, 36, 1));
        visit.setAdmitAt(dateTime(value(pv1, 44, 1)));
        visit.setDischargeAt(dateTime(value(pv1, 45, 1)));
        return visit;
    }

    private static Hl7PatientContact mapContact(Segment nk1) {
        Hl7PatientContact contact = new Hl7PatientContact();
        contact.setSetId(integer(value(nk1, 1, 1)));
        contact.setName(personName(nk1, 2, XPN));
        contact.setRelationshipCode(value(nk1, 3, 1));
        contact.setRelationshipText(value(nk1, 3, 2));
        contact.setAddressLine1(value(nk1, 4, 1));
        contact.setAddressLine2(value(nk1, 4, 2));
        contact.setCity(value(nk1, 4, 3));
        contact.setState(value(nk1, 4, 4));
        contact.setPostalCode(value(nk1, 4, 5));
        contact.setCountry(value(nk1, 4, 6));
        contact.setHomePhone(phone(nk1, 5));
        contact.setBusinessPhone(phone(nk1, 6));
        contact.setEmail(firstNonNull(email(nk1, 5), email(nk1, 6)));
        contact.setContactRole(codedText(nk1, 7));
        return contact;
    }

    private static Hl7Insurance mapInsurance(Segment in1) {
        Hl7Insurance insurance = new Hl7Insurance();
        insurance.setSetId(integer(value(in1, 1, 1)));
        insurance.setPlanId(value(in1, 2, 1));
        insurance.setPlanName(value(in1, 2, 2));
        insurance.setCompanyId(value(in1, 3, 1));
        insurance.setCompanyName(value(in1, 4, 1));
        insurance.setCompanyAddressLine1(value(in1, 5, 1));
        insurance.setCompanyCity(value(in1, 5, 3));
        insurance.setCompanyState(value(in1, 5, 4));
        insurance.setCompanyPostalCode(value(in1, 5, 5));
        insurance.setCompanyPhone(phone(in1, 7));
        insurance.setGroupNumber(value(in1, 8, 1));
        insurance.setGroupName(value(in1, 9, 1));
        insurance.setEffectiveDate(date(value(in1, 12, 1)));
        insurance.setExpirationDate(date(value(in1, 13, 1)));
        insurance.setPlanType(value(in1, 15, 1));
        insurance.setInsuredName(personName(in1, 16, XPN));
        insurance.setInsuredRelationshipCode(value(in1, 17, 1));
        insurance.setInsuredRelationshipText(value(in1, 17, 2));
        insurance.setInsuredDateOfBirth(date(value(in1, 18, 1)));
        insurance.setCoordinationPriority(value(in1, 22, 1));
        insurance.setPolicyNumber(value(in1, 36, 1));
        insurance.setMemberId(value(in1, 49, 1));
        return insurance;
    }

    private static Hl7Guarantor mapGuarantor(Segment gt1) {
        Hl7Guarantor guarantor = new Hl7Guarantor();
        guarantor.setSetId(integer(value(gt1, 1, 1)));
        guarantor.setGuarantorNumber(value(gt1, 2, 1));
        guarantor.setName(personName(gt1, 3, XPN));
        guarantor.setAddressLine1(value(gt1, 5, 1));
        guarantor.setCity(value(gt1, 5, 3));
        guarantor.setState(value(gt1, 5, 4));
        guarantor.setPostalCode(value(gt1, 5, 5));
        guarantor.setHomePhone(phone(gt1, 6));
        guarantor.setBusinessPhone(phone(gt1, 7));
        guarantor.setDateOfBirth(date(value(gt1, 8, 1)));
        guarantor.setSex(value(gt1, 9, 1));
        guarantor.setGuarantorType(value(gt1, 10, 1));
        guarantor.setRelationshipCode(value(gt1, 11, 1));
        guarantor.setRelationshipText(value(gt1, 11, 2));
        return guarantor;
    }

    private static Hl7Diagnosis mapDiagnosis(Segment dg1) {
        Hl7Diagnosis diagnosis = new Hl7Diagnosis();
        diagnosis.setSetId(integer(value(dg1, 1, 1)));
        diagnosis.setCode(value(dg1, 3, 1));
        diagnosis.setDescription(firstNonNull(value(dg1, 3, 2), value(dg1, 4, 1)));
        diagnosis.setCodingSystem(firstNonNull(value(dg1, 3, 3), value(dg1, 2, 1)));
        diagnosis.setDiagnosedAt(dateTime(value(dg1, 5, 1)));
        diagnosis.setDiagnosisType(value(dg1, 6, 1));
        diagnosis.setPriority(integer(value(dg1, 15, 1)));
        diagnosis.setClinicianName(personName(dg1, 16, XCN));
        return diagnosis;
    }

    private static Hl7Procedure mapProcedure(Segment pr1) {
        Hl7Procedure procedure = new Hl7Procedure();
        procedure.setSetId(integer(value(pr1, 1, 1)));
        procedure.setCode(value(pr1, 3, 1));
        procedure.setDescription(firstNonNull(value(pr1, 3, 2), value(pr1, 4, 1)));
        procedure.setCodingSystem(firstNonNull(value(pr1, 3, 3), value(pr1, 2, 1)));
        procedure.setCodeType(ProcedureCodeTypes.classify(procedure.getCodingSystem(), procedure.getCode()));
        procedure.setPerformedAt(dateTime(value(pr1, 5, 1)));
        procedure.setMinutes(integer(value(pr1, 7, 1)));
        procedure.setSurgeonId(value(pr1, 11, 1));
        procedure.setSurgeonName(personName(pr1, 11, XCN));
        procedure.setPriority(integer(value(pr1, 14, 1)));
        procedure.setAssociatedDiagnosisCode(value(pr1, 15, 1));
        procedure.setModifiers(joined(pr1, 16, 1));
        return procedure;
    }

    private static Hl7Charge mapCharge(Segment ft1) {
        Hl7Charge charge = new Hl7Charge();
        charge.setSetId(integer(value(ft1, 1, 1)));
        charge.setTransactionId(value(ft1, 2, 1));
        charge.setTransactionDate(dateTime(value(ft1, 4, 1)));
        charge.setPostingDate(dateTime(value(ft1, 5, 1)));
        charge.setTransactionType(value(ft1, 6, 1));
        charge.setTransactionCode(value(ft1, 7, 1));
        charge.setTransactionDescription(firstNonNull(value(ft1, 7, 2), value(ft1, 8, 1)));
        charge.setQuantity(decimal(value(ft1, 10, 1)));
        charge.setAmount(decimal(value(ft1, 11, 1)));
        charge.setUnitAmount(decimal(value(ft1, 12, 1)));
        charge.setDepartmentCode(value(ft1, 13, 1));
        charge.setDiagnosisCodes(joined(ft1, 19, 1));
        charge.setPerformedBy(personName(ft1, 20, XCN));
        charge.setOrderedBy(personName(ft1, 21, XCN));

        // The billed code belongs in FT1-25, but many chargemasters send the CPT as the transaction code (FT1-7).
        String code = value(ft1, 25, 1);
        String description = value(ft1, 25, 2);
        String codeType = ProcedureCodeTypes.classify(value(ft1, 25, 3), code);
        if (code == null) {
            String transactionCodeType = ProcedureCodeTypes.classify(value(ft1, 7, 3), charge.getTransactionCode());
            if (ProcedureCodeTypes.isBillingCode(transactionCodeType)) {
                code = charge.getTransactionCode();
                description = charge.getTransactionDescription();
                codeType = transactionCodeType;
            }
        }
        charge.setProcedureCode(code);
        charge.setProcedureDescription(description);
        charge.setProcedureCodeType(codeType);
        charge.setProcedureModifiers(joined(ft1, 26, 1));
        return charge;
    }

    private static Hl7Allergy mapAllergy(Segment al1) {
        Hl7Allergy allergy = new Hl7Allergy();
        allergy.setSetId(integer(value(al1, 1, 1)));
        allergy.setAllergenType(codedText(al1, 2));
        allergy.setAllergenCode(value(al1, 3, 1));
        allergy.setAllergenText(value(al1, 3, 2));
        allergy.setSeverity(codedText(al1, 4));
        allergy.setReactions(joined(al1, 5, 1));
        allergy.setIdentifiedDate(date(value(al1, 6, 1)));
        return allergy;
    }

    private static Hl7Observation mapObservation(Segment obx) {
        Hl7Observation observation = new Hl7Observation();
        observation.setSetId(integer(value(obx, 1, 1)));
        observation.setValueType(value(obx, 2, 1));
        observation.setObservationCode(value(obx, 3, 1));
        observation.setObservationText(value(obx, 3, 2));
        observation.setCodingSystem(value(obx, 3, 3));
        boolean coded = "CE".equals(observation.getValueType()) || "CWE".equals(observation.getValueType());
        observation.setObservationValue(coded ? codedText(obx, 5) : joined(obx, 5, 1));
        observation.setUnits(firstNonNull(value(obx, 6, 1), value(obx, 6, 2)));
        observation.setReferenceRange(value(obx, 7, 1));
        observation.setAbnormalFlags(joined(obx, 8, 1));
        observation.setResultStatus(value(obx, 11, 1));
        observation.setObservedAt(dateTime(value(obx, 14, 1)));
        return observation;
    }

    private static String lastFourDigits(String value) {
        if (value == null) {
            return null;
        }
        String digits = value.replaceAll("\\D", "");
        return digits.length() < 4 ? null : digits.substring(digits.length() - 4);
    }
}
