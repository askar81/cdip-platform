package com.hl7parser.fileprocess.consumer.extract;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.StringJoiner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.hl7parser.fileprocess.common.PatientIdentifiers;

import ca.uhn.hl7v2.HL7Exception;
import ca.uhn.hl7v2.HapiContext;
import ca.uhn.hl7v2.model.Message;
import ca.uhn.hl7v2.parser.PipeParser;
import ca.uhn.hl7v2.util.Terser;

/**
 * Parses a single-patient HL7 message with HAPI and reads its identifiers through Terser paths.
 * <p>
 * The {@code /.} prefix searches the whole message tree, so the same paths work whether PID is a direct
 * child (ADT_A01) or sits in a repeating group (ADT_A39 PATIENT). Messages are parsed into canonical v2.5.1
 * structures (see {@code Hl7Contexts}), so the paths do not depend on the sender's HL7 version.
 */
@Component
public class Hl7MetadataExtractor {

    private static final Logger log = LoggerFactory.getLogger(Hl7MetadataExtractor.class);

    static final int MAX_MRN_LENGTH = 64;
    static final int MAX_NAME_LENGTH = 256;
    static final int MAX_EVENT_LENGTH = 16;

    private final PipeParser parser;

    public Hl7MetadataExtractor(HapiContext hapiContext) {
        this.parser = hapiContext.getPipeParser();
    }

    public Hl7PatientMetadata extract(String rawHl7) {
        return extract(parse(rawHl7));
    }

    /** Parses once so the metadata and the clinical mapping can share the same message tree. */
    public Message parse(String rawHl7) {
        if (rawHl7 == null || rawHl7.isBlank()) {
            throw new Hl7ExtractionException("Empty HL7 payload");
        }
        try {
            return parser.parse(normalizeSegmentTerminators(rawHl7));
        } catch (HL7Exception e) {
            // HAPI echoes payload fragments (PHI) in its messages; keep them in the cause, which is carried
            // only in the DLT stack-trace header, never in this message, which ends up in application logs.
            throw new Hl7ExtractionException("Unparseable HL7 payload (" + e.getClass().getSimpleName() + ")", e);
        }
    }

    public Hl7PatientMetadata extract(Message message) {
        Terser terser = new Terser(message);
        String eventType = get(terser, "/MSH-9-1");
        if (eventType == null) {
            throw new Hl7ExtractionException("MSH-9.1 message code is missing");
        }
        String triggerEvent = firstNonBlank(get(terser, "/MSH-9-2"), get(terser, "/.EVN-1"));
        String controlId = get(terser, "/MSH-10");

        String mrn;
        try {
            mrn = PatientIdentifiers.resolveMrn(message)
                    .orElseThrow(() -> new Hl7ExtractionException("PID-3 carries no patient identifier"));
        } catch (HL7Exception e) {
            throw new Hl7ExtractionException("PID segment cannot be read (" + e.getClass().getSimpleName() + ")", e);
        }
        if (mrn.length() > MAX_MRN_LENGTH) {
            throw new Hl7ExtractionException("MRN exceeds " + MAX_MRN_LENGTH + " characters");
        }

        return new Hl7PatientMetadata(
                mrn,
                truncate(formatName(terser), MAX_NAME_LENGTH, "patient name", controlId),
                parseHl7Date(get(terser, "/.PID-7-1"), controlId),
                truncate(eventType, MAX_EVENT_LENGTH, "event type", controlId),
                truncate(triggerEvent, MAX_EVENT_LENGTH, "trigger event", controlId),
                controlId,
                get(terser, "/MSH-3-1"),
                get(terser, "/MSH-4-1"));
    }

    /** PID-5 (XPN): family^given^middle -> "FAMILY, GIVEN MIDDLE". */
    private static String formatName(Terser terser) {
        String family = get(terser, "/.PID-5-1");
        String given = get(terser, "/.PID-5-2");
        String middle = get(terser, "/.PID-5-3");

        StringJoiner givenNames = new StringJoiner(" ");
        if (given != null) {
            givenNames.add(given);
        }
        if (middle != null) {
            givenNames.add(middle);
        }
        if (family == null) {
            return givenNames.length() == 0 ? null : givenNames.toString();
        }
        return givenNames.length() == 0 ? family : family + ", " + givenNames;
    }

    /** HL7 DTM is YYYY[MM[DD[HHMM[SS]]]][+/-ZZZZ]; staging only needs the calendar date. */
    private static LocalDate parseHl7Date(String value, String controlId) {
        if (value == null) {
            return null;
        }
        if (value.length() < 8) {
            log.warn("PID-7 of control ID {} has reduced precision ({} chars); date of birth left empty",
                    controlId, value.length());
            return null;
        }
        try {
            return LocalDate.parse(value.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE);
        } catch (DateTimeParseException e) {
            log.warn("PID-7 of control ID {} is not a valid date; date of birth left empty", controlId);
            return null;
        }
    }

    private static String get(Terser terser, String path) {
        try {
            String value = terser.get(path);
            return value == null || value.isBlank() ? null : value.trim();
        } catch (HL7Exception e) {
            return null;
        }
    }

    private static String firstNonBlank(String first, String second) {
        return first != null ? first : second;
    }

    private static String truncate(String value, int max, String field, String controlId) {
        if (value == null || value.length() <= max) {
            return value;
        }
        log.warn("Truncating {} of control ID {} to {} characters", field, controlId, max);
        return value.substring(0, max);
    }

    /** Tolerates LF / CRLF payloads from producers other than the splitter. */
    private static String normalizeSegmentTerminators(String raw) {
        return raw.replace("\r\n", "\r").replace('\n', '\r').strip();
    }
}
