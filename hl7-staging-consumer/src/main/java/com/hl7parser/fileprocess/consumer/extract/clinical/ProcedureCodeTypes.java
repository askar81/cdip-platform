package com.hl7parser.fileprocess.consumer.extract.clinical;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Classifies a procedure code by its HL7 coding system (table 0396), falling back to the code's shape
 * when the sender left the coding system blank.
 */
public final class ProcedureCodeTypes {

    public static final String CPT = "CPT";
    public static final String HCPCS = "HCPCS";
    public static final String ICD10PCS = "ICD10PCS";
    public static final String ICD9CM = "ICD9CM";
    public static final String OTHER = "OTHER";
    public static final String UNKNOWN = "UNKNOWN";

    /** Category I (5 digits), Category II (####F), Category III (####T), PLA (####U). */
    private static final Pattern CPT_SHAPE = Pattern.compile("\\d{4}[0-9FTU]");
    /** HCPCS Level II: one letter followed by four digits, e.g. J1100, G0008. */
    private static final Pattern HCPCS_SHAPE = Pattern.compile("[A-V]\\d{4}");

    private ProcedureCodeTypes() {
    }

    public static String classify(String codingSystem, String code) {
        if (code == null) {
            return null;
        }
        String system = codingSystem == null ? "" : codingSystem.trim().toUpperCase(Locale.ROOT);
        return switch (system) {
            case "C4", "C5", "CPT", "CPT4", "CPT-4" -> CPT;
            case "HCPCS", "HCPT", "HPC" -> HCPCS;
            case "I10P", "ICD10PCS", "ICD-10-PCS" -> ICD10PCS;
            case "I9CP", "I9C" -> ICD9CM;
            case "" -> classifyByShape(code.trim().toUpperCase(Locale.ROOT));
            default -> OTHER;
        };
    }

    public static boolean isBillingCode(String codeType) {
        return CPT.equals(codeType) || HCPCS.equals(codeType);
    }

    private static String classifyByShape(String code) {
        if (CPT_SHAPE.matcher(code).matches()) {
            return CPT;
        }
        if (HCPCS_SHAPE.matcher(code).matches()) {
            return HCPCS;
        }
        return UNKNOWN;
    }
}
