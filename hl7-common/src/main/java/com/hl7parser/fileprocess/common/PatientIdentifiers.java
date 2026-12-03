package com.hl7parser.fileprocess.common;

import java.util.Optional;

import ca.uhn.hl7v2.HL7Exception;
import ca.uhn.hl7v2.model.Message;
import ca.uhn.hl7v2.model.Segment;
import ca.uhn.hl7v2.util.Terser;

/**
 * Resolves the Medical Record Number from PID-3 (Patient Identifier List).
 * <p>
 * PID-3 repeats; the repetition whose identifier type code (PID-3.5) is {@code MR} wins.
 * If no repetition is typed as MR, the first non-blank identifier is used.
 */
public final class PatientIdentifiers {

    private static final String MRN_TYPE_CODE = "MR";
    private static final int PID_IDENTIFIER_LIST = 3;
    private static final int CX_ID_NUMBER = 1;
    private static final int CX_IDENTIFIER_TYPE_CODE = 5;

    private PatientIdentifiers() {
    }

    public static Optional<String> resolveMrn(Message message) throws HL7Exception {
        Segment pid = new Terser(message).getSegment("/.PID");
        int repetitions = pid.getField(PID_IDENTIFIER_LIST).length;

        String firstIdentifier = null;
        for (int rep = 0; rep < repetitions; rep++) {
            String id = Terser.get(pid, PID_IDENTIFIER_LIST, rep, CX_ID_NUMBER, 1);
            if (id == null || id.isBlank()) {
                continue;
            }
            String typeCode = Terser.get(pid, PID_IDENTIFIER_LIST, rep, CX_IDENTIFIER_TYPE_CODE, 1);
            if (MRN_TYPE_CODE.equalsIgnoreCase(typeCode)) {
                return Optional.of(id.trim());
            }
            if (firstIdentifier == null) {
                firstIdentifier = id.trim();
            }
        }
        return Optional.ofNullable(firstIdentifier);
    }
}
