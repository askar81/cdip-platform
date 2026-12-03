package com.hl7parser.fileprocess.consumer.extract.clinical;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.hl7parser.fileprocess.common.Hl7Contexts;
import com.hl7parser.fileprocess.consumer.extract.Hl7MetadataExtractor;
import com.hl7parser.fileprocess.consumer.extract.Hl7PatientMetadata;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Charge;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Insurance;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Patient;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Procedure;
import com.hl7parser.fileprocess.consumer.persistence.Hl7StagingRecord;
import com.hl7parser.fileprocess.consumer.persistence.Hl7Visit;

import ca.uhn.hl7v2.model.Message;

/** Runs the repository's sample file through parse + metadata + clinical mapping. */
class Hl7ClinicalMapperTest {

    private static final Path SAMPLE = Path.of("..", "samples", "full_clinical_batch.hl7");

    private static final Hl7MetadataExtractor extractor = new Hl7MetadataExtractor(Hl7Contexts.newLenientContext());
    private static final Hl7ClinicalMapper mapper = new Hl7ClinicalMapper();

    private static List<Hl7StagingRecord> records;

    @BeforeAll
    static void mapSampleFile() throws Exception {
        records = new ArrayList<>();
        for (String raw : messagesIn(SAMPLE)) {
            Message message = extractor.parse(raw);
            Hl7PatientMetadata metadata = extractor.extract(message);
            Hl7StagingRecord record = new Hl7StagingRecord("t-" + metadata.messageControlId(), metadata.mrn(),
                    metadata.patientName(), metadata.dateOfBirth(), metadata.eventType(), metadata.triggerEvent(),
                    metadata.messageControlId(), SAMPLE.getFileName().toString(), 0, 0L, raw, Instant.now());
            mapper.populate(record, message);
            records.add(record);
        }
        assertThat(records).extracting(Hl7StagingRecord::getMessageControlId)
                .containsExactly("MSG10001", "MSG10002", "MSG10003");
    }

    @Test
    void mapsFullDemographics() {
        Hl7Patient patient = records.get(0).getPatient();

        assertThat(patient.getMrn()).isEqualTo("MRN200001");
        assertThat(patient.getAccountNumber()).isEqualTo("ACCT7788001");
        assertThat(patient.getFamilyName()).isEqualTo("MARTINEZ");
        assertThat(patient.getGivenName()).isEqualTo("ELENA");
        assertThat(patient.getMiddleName()).isEqualTo("R");
        assertThat(patient.getNamePrefix()).isEqualTo("MRS");
        assertThat(patient.getMotherMaidenName()).isEqualTo("GARCIA");
        assertThat(patient.getDateOfBirth()).isEqualTo(LocalDate.of(1972, 8, 15));
        assertThat(patient.getSex()).isEqualTo("F");
        assertThat(patient.getRaceText()).isEqualTo("White");
        assertThat(patient.getEthnicityText()).isEqualTo("Hispanic or Latino");
        assertThat(patient.getMaritalStatus()).isEqualTo("Married");
        assertThat(patient.getPrimaryLanguage()).isEqualTo("Spanish");
        assertThat(patient.getReligion()).isEqualTo("Catholic");
        assertThat(patient.getAddressLine1()).isEqualTo("455 OAK AVE");
        assertThat(patient.getAddressLine2()).isEqualTo("APT 3B");
        assertThat(patient.getCity()).isEqualTo("CHICAGO");
        assertThat(patient.getState()).isEqualTo("IL");
        assertThat(patient.getPostalCode()).isEqualTo("60614");
        assertThat(patient.getCounty()).isEqualTo("COOK");
        assertThat(patient.getHomePhone()).isEqualTo("(312)555-0142");
        assertThat(patient.getBusinessPhone()).isEqualTo("(312)555-0199");
        assertThat(patient.getEmail()).isEqualTo("elena.martinez@example.com");
        assertThat(patient.getSsnLast4()).isEqualTo("6789");
    }

    @Test
    void mapsContactsAndVisit() {
        Hl7StagingRecord registration = records.get(0);

        assertThat(registration.getContacts()).hasSize(2);
        assertThat(registration.getContacts().get(0).getName()).isEqualTo("MARTINEZ, CARLOS J");
        assertThat(registration.getContacts().get(0).getRelationshipText()).isEqualTo("Spouse");
        assertThat(registration.getContacts().get(0).getContactRole()).isEqualTo("Emergency Contact");
        assertThat(registration.getContacts().get(1).getEmail()).isEqualTo("sofia.m@example.com");

        Hl7Visit visit = registration.getVisit();
        assertThat(visit.getPatientClass()).isEqualTo("O");
        assertThat(visit.getPointOfCare()).isEqualTo("CARD");
        assertThat(visit.getRoom()).isEqualTo("204");
        assertThat(visit.getFacility()).isEqualTo("HOSP_A");
        assertThat(visit.getAttendingDoctorId()).isEqualTo("1234567890");
        assertThat(visit.getAttendingDoctorName()).isEqualTo("PATEL, ANIL K");
        assertThat(visit.getReferringDoctorName()).isEqualTo("NGUYEN, LINDA");
        assertThat(visit.getVisitNumber()).isEqualTo("VN5550001");
        assertThat(visit.getFinancialClass()).isEqualTo("BC");
        assertThat(visit.getAdmitAt()).isEqualTo(LocalDateTime.of(2026, 9, 30, 9, 15, 0));
        assertThat(visit.getAdmitReason()).isEqualTo("Chest pain, unspecified");
    }

    @Test
    void mapsPrimaryAndSecondaryInsuranceAndGuarantor() {
        List<Hl7Insurance> insurances = records.get(0).getInsurances();
        assertThat(insurances).hasSize(2);

        Hl7Insurance primary = insurances.get(0);
        assertThat(primary.getSetId()).isEqualTo(1);
        assertThat(primary.getPlanName()).isEqualTo("Blue Cross PPO Gold");
        assertThat(primary.getCompanyName()).isEqualTo("Blue Cross Blue Shield of Illinois");
        assertThat(primary.getCompanyPhone()).isEqualTo("(800)555-2583");
        assertThat(primary.getGroupNumber()).isEqualTo("GRP44521");
        assertThat(primary.getGroupName()).isEqualTo("Acme Manufacturing");
        assertThat(primary.getEffectiveDate()).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(primary.getExpirationDate()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(primary.getPlanType()).isEqualTo("PPO");
        assertThat(primary.getInsuredRelationshipText()).isEqualTo("Self");
        assertThat(primary.getPolicyNumber()).isEqualTo("POL88812345");
        assertThat(primary.getMemberId()).isEqualTo("XJH998877665");

        assertThat(insurances.get(1).getCompanyName()).isEqualTo("Medicare");
        assertThat(insurances.get(1).getPolicyNumber()).isEqualTo("MCR1EG4TE5MK73");

        assertThat(records.get(0).getGuarantors()).singleElement().satisfies(guarantor -> {
            assertThat(guarantor.getName()).isEqualTo("MARTINEZ, ELENA R");
            assertThat(guarantor.getRelationshipText()).isEqualTo("Self");
            assertThat(guarantor.getDateOfBirth()).isEqualTo(LocalDate.of(1972, 8, 15));
        });
    }

    @Test
    void mapsDiagnosesProceduresAllergiesAndObservations() {
        Hl7StagingRecord registration = records.get(0);

        assertThat(registration.getDiagnoses()).hasSize(2);
        assertThat(registration.getDiagnoses().get(0).getCode()).isEqualTo("R07.9");
        assertThat(registration.getDiagnoses().get(0).getCodingSystem()).isEqualTo("I10");
        assertThat(registration.getDiagnoses().get(0).getDiagnosisType()).isEqualTo("A");
        assertThat(registration.getDiagnoses().get(0).getPriority()).isEqualTo(1);
        assertThat(registration.getDiagnoses().get(0).getClinicianName()).isEqualTo("PATEL, ANIL K");

        List<Hl7Procedure> procedures = registration.getProcedures();
        assertThat(procedures).extracting(Hl7Procedure::getCode).containsExactly("93000", "71046");
        assertThat(procedures).extracting(Hl7Procedure::getCodeType).containsOnly(ProcedureCodeTypes.CPT);
        assertThat(procedures.get(0).getModifiers()).isEqualTo("26");
        assertThat(procedures.get(0).getMinutes()).isEqualTo(15);
        assertThat(procedures.get(0).getSurgeonName()).isEqualTo("PATEL, ANIL K");
        assertThat(procedures.get(0).getAssociatedDiagnosisCode()).isEqualTo("R07.9");

        assertThat(registration.getAllergies()).hasSize(2);
        assertThat(registration.getAllergies().get(0).getAllergenText()).isEqualTo("Penicillin");
        assertThat(registration.getAllergies().get(0).getSeverity()).isEqualTo("Severe");
        assertThat(registration.getAllergies().get(0).getReactions()).isEqualTo("Hives, Anaphylaxis");

        assertThat(registration.getObservations()).hasSize(2);
        assertThat(registration.getObservations().get(1).getObservationText()).isEqualTo("Body weight");
        assertThat(registration.getObservations().get(1).getObservationValue()).isEqualTo("68");
        assertThat(registration.getObservations().get(1).getUnits()).isEqualTo("kg");
    }

    @Test
    void mapsChargesWithCptAndHcpcsCodes() {
        Hl7StagingRecord dft = records.get(1);
        assertThat(dft.getEventType()).isEqualTo("DFT");
        assertThat(dft.getDiagnoses()).hasSize(2);

        List<Hl7Charge> charges = dft.getCharges();
        assertThat(charges).hasSize(3);

        Hl7Charge ecg = charges.get(0);
        assertThat(ecg.getTransactionId()).isEqualTo("TXN900001");
        assertThat(ecg.getTransactionType()).isEqualTo("CG");
        assertThat(ecg.getProcedureCode()).isEqualTo("93000");
        assertThat(ecg.getProcedureCodeType()).isEqualTo(ProcedureCodeTypes.CPT);
        assertThat(ecg.getProcedureModifiers()).isEqualTo("26");
        assertThat(ecg.getAmount()).isEqualByComparingTo(new BigDecimal("125.00"));
        assertThat(ecg.getQuantity()).isEqualByComparingTo(BigDecimal.ONE);
        assertThat(ecg.getPerformedBy()).isEqualTo("PATEL, ANIL K");
        assertThat(ecg.getOrderedBy()).isEqualTo("NGUYEN, LINDA");

        Hl7Charge xray = charges.get(1);
        assertThat(xray.getProcedureModifiers()).isEqualTo("TC, 59");
        assertThat(xray.getDiagnosisCodes()).isEqualTo("R07.9, I10");

        // No FT1-25: the HCPCS code is taken from the transaction code (FT1-7).
        Hl7Charge drug = charges.get(2);
        assertThat(drug.getProcedureCode()).isEqualTo("J1100");
        assertThat(drug.getProcedureCodeType()).isEqualTo(ProcedureCodeTypes.HCPCS);
        assertThat(drug.getUnitAmount()).isEqualByComparingTo(new BigDecimal("4.60"));
    }

    @Test
    void sparseMessageMapsWhatIsPresent() {
        Hl7StagingRecord update = records.get(2);

        assertThat(update.getPatient().getMrn()).isEqualTo("MRN200002");
        assertThat(update.getPatient().getHomePhone()).isEqualTo("(847) 5550123");
        assertThat(update.getPatient().getSsnLast4()).isNull();
        assertThat(update.getVisit().getPatientClass()).isEqualTo("I");
        assertThat(update.getVisit().getAttendingDoctorName()).isEqualTo("OKAFOR, JAMES");
        assertThat(update.getInsurances()).isEmpty();
        assertThat(update.getCharges()).isEmpty();
    }

    @Test
    void classifiesProcedureCodes() {
        assertThat(ProcedureCodeTypes.classify("C4", "99213")).isEqualTo(ProcedureCodeTypes.CPT);
        assertThat(ProcedureCodeTypes.classify(null, "0001U")).isEqualTo(ProcedureCodeTypes.CPT);
        assertThat(ProcedureCodeTypes.classify(null, "G0008")).isEqualTo(ProcedureCodeTypes.HCPCS);
        assertThat(ProcedureCodeTypes.classify("I10P", "0BH17EZ")).isEqualTo(ProcedureCodeTypes.ICD10PCS);
        assertThat(ProcedureCodeTypes.classify(null, "CHG-1234")).isEqualTo(ProcedureCodeTypes.UNKNOWN);
    }

    /** Splits a batch file into MSH-delimited messages, skipping FHS/BHS/BTS/FTS envelopes. */
    private static List<String> messagesIn(Path file) throws Exception {
        List<String> messages = new ArrayList<>();
        StringBuilder current = null;
        for (String line : Files.readAllLines(file)) {
            if (line.startsWith("MSH")) {
                if (current != null) {
                    messages.add(current.toString());
                }
                current = new StringBuilder(line);
            } else if (current != null && !line.isBlank() && !line.matches("^(FHS|BHS|BTS|FTS).*")) {
                current.append('\r').append(line);
            }
        }
        if (current != null) {
            messages.add(current.toString());
        }
        return messages;
    }
}
