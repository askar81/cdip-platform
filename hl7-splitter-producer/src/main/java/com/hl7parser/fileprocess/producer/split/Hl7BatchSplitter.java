package com.hl7parser.fileprocess.producer.split;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.regex.Pattern;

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
 * Streams an HL7 batch file and emits one HL7 message per patient event.
 * <p>
 * Splitting happens at two levels:
 * <ol>
 *   <li><b>Batch level</b> - FHS/BHS/BTS/FTS envelopes are stripped and the stream is cut at every MSH.</li>
 *   <li><b>Patient level</b> - a message carrying several patient groups (e.g. an ADT^A40 with repeating
 *       PID/MRG groups, or a custom multi-patient feed) is fanned out into one message per PID group. Each
 *       derived message keeps the original header segments (MSH, EVN, ...) and gets MSH-10 suffixed with
 *       {@code -n} through the HAPI Terser.</li>
 * </ol>
 * Every candidate message is parsed with HAPI before it is emitted. Anything malformed is handed to the
 * reject callback and the loop carries on; one bad message never stops the rest of the file.
 * <p>
 * The file is read line by line, so memory use depends on the largest single message, not on file size.
 */
@Component
public class Hl7BatchSplitter {

    private static final Logger log = LoggerFactory.getLogger(Hl7BatchSplitter.class);

    private static final Set<String> ENVELOPE_SEGMENTS = Set.of("FHS", "BHS", "BTS", "FTS");
    private static final Pattern SEGMENT_ID = Pattern.compile("[A-Z][A-Z0-9]{2}");
    private static final String MESSAGE_HEADER = "MSH";
    private static final String PATIENT_SEGMENT = "PID";
    private static final String SEGMENT_TERMINATOR = "\r";
    /** MSH|^~\& - the shortest MSH that still declares all encoding characters. */
    private static final int MIN_MSH_LENGTH = 8;

    private final PipeParser parser;

    public Hl7BatchSplitter(HapiContext hapiContext) {
        this.parser = hapiContext.getPipeParser();
    }

    /**
     * @param sourceName       logical file name used for lineage and tracking IDs
     * @param reader           source; any of CR, LF or CRLF segment terminators are accepted
     * @param onPatientMessage receives each isolated single-patient message, in file order
     * @param onRejected       receives malformed content; never throws out of the split loop
     */
    public SplitSummary split(String sourceName,
                              BufferedReader reader,
                              Consumer<Hl7PatientMessage> onPatientMessage,
                              Consumer<RejectedHl7Message> onRejected) throws IOException {
        SplitRun run = new SplitRun(sourceName, onPatientMessage, onRejected);
        String line;
        int lineNumber = 0;
        while ((line = reader.readLine()) != null) {
            run.accept(stripMllpFraming(line), ++lineNumber);
        }
        return run.finish();
    }

    /** Files captured from an MLLP listener often still carry the 0x0B / 0x1C framing bytes. */
    private static String stripMllpFraming(String line) {
        return line.replace("\u000b", "").replace("\u001c", "");
    }

    static String trackingIdFor(String sourceName, int messageSequence, int patientSequence, String payload) {
        String seed = sourceName + '|' + messageSequence + '|' + patientSequence + '|' + payload;
        return UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8)).toString();
    }

    /** Mutable state for a single file; not shared between threads. */
    private final class SplitRun {

        private final String sourceName;
        private final Consumer<Hl7PatientMessage> onPatientMessage;
        private final Consumer<RejectedHl7Message> onRejected;

        private List<String> openSegments;
        private int openStartLine;

        private int messageSequence;
        private int messagesInCurrentBatch;
        private int patientEvents;
        private int rejected;
        private boolean batchCountMismatch;

        SplitRun(String sourceName,
                 Consumer<Hl7PatientMessage> onPatientMessage,
                 Consumer<RejectedHl7Message> onRejected) {
            this.sourceName = sourceName;
            this.onPatientMessage = onPatientMessage;
            this.onRejected = onRejected;
        }

        void accept(String segment, int lineNumber) {
            if (segment.isBlank()) {
                return;
            }
            String segmentId = segment.length() >= 3 ? segment.substring(0, 3) : segment;

            if (ENVELOPE_SEGMENTS.contains(segmentId)) {
                completeOpenMessage();
                handleEnvelopeSegment(segmentId, segment, lineNumber);
            } else if (MESSAGE_HEADER.equals(segmentId)) {
                completeOpenMessage();
                openSegments = new ArrayList<>();
                openSegments.add(segment);
                openStartLine = lineNumber;
            } else if (openSegments != null) {
                openSegments.add(segment);
            } else {
                reject(0, lineNumber, segment, "Segment '" + safeId(segmentId) + "' found outside of an MSH-delimited message");
            }
        }

        SplitSummary finish() {
            completeOpenMessage();
            return new SplitSummary(messageSequence, patientEvents, rejected, batchCountMismatch);
        }

        private void handleEnvelopeSegment(String segmentId, String segment, int lineNumber) {
            switch (segmentId) {
                case "BHS" -> {
                    messagesInCurrentBatch = 0;
                    log.debug("Batch header at line {} of {}", lineNumber, sourceName);
                }
                case "BTS" -> verifyBatchCount(segment, lineNumber);
                default -> log.debug("{} envelope segment at line {} of {}", segmentId, lineNumber, sourceName);
            }
        }

        /** BTS-1 declares how many messages the batch holds; a mismatch usually means truncation upstream. */
        private void verifyBatchCount(String bts, int lineNumber) {
            String[] fields = bts.split(Pattern.quote(String.valueOf(bts.length() > 3 ? bts.charAt(3) : '|')), -1);
            if (fields.length < 2 || fields[1].isBlank()) {
                return;
            }
            try {
                int declared = Integer.parseInt(fields[1].trim());
                if (declared != messagesInCurrentBatch) {
                    batchCountMismatch = true;
                    log.warn("BTS at line {} of {} declares {} messages but {} were read",
                            lineNumber, sourceName, declared, messagesInCurrentBatch);
                }
            } catch (NumberFormatException e) {
                log.warn("BTS at line {} of {} has a non-numeric message count", lineNumber, sourceName);
            }
        }

        private void completeOpenMessage() {
            if (openSegments == null) {
                return;
            }
            List<String> segments = openSegments;
            int startLine = openStartLine;
            openSegments = null;

            int sequence = ++messageSequence;
            messagesInCurrentBatch++;
            String raw = String.join(SEGMENT_TERMINATOR, segments);

            Optional<String> defect = findStructuralDefect(segments);
            if (defect.isPresent()) {
                reject(sequence, startLine, raw, defect.get());
                return;
            }

            Message parsed;
            try {
                parsed = parser.parse(raw);
            } catch (HL7Exception e) {
                // HAPI messages can echo payload fragments (PHI); the raw message is quarantined separately.
                reject(sequence, startLine, raw, "HAPI parse failure (" + e.getClass().getSimpleName() + ")");
                return;
            }

            List<List<String>> patientGroups = groupByPatient(segments);
            if (patientGroups.size() <= 1) {
                // Single-patient message: publish the original bytes untouched for full fidelity.
                emit(parsed, raw, sequence, 1, startLine);
                return;
            }

            log.info("Message #{} in {} carries {} patient groups; splitting into discrete messages",
                    sequence, sourceName, patientGroups.size());
            String baseControlId = terserGet(parsed, "/MSH-10");
            for (int i = 0; i < patientGroups.size(); i++) {
                int patientSequence = i + 1;
                String derivedRaw = String.join(SEGMENT_TERMINATOR, patientGroups.get(i));
                try {
                    Message derived = parser.parse(derivedRaw);
                    new Terser(derived).set("/MSH-10", baseControlId + "-" + patientSequence);
                    emit(derived, parser.encode(derived), sequence, patientSequence, startLine);
                } catch (HL7Exception e) {
                    reject(sequence, startLine, derivedRaw,
                            "Patient group " + patientSequence + " could not be rebuilt (" + e.getClass().getSimpleName() + ")");
                }
            }
        }

        private void emit(Message message, String payload, int sequence, int patientSequence, int startLine) {
            String controlId = terserGet(message, "/MSH-10");
            String messageCode = terserGet(message, "/MSH-9-1");
            String triggerEvent = terserGet(message, "/MSH-9-2");
            if (isBlank(controlId) || isBlank(messageCode)) {
                reject(sequence, startLine, payload, "Missing MSH-9 message type or MSH-10 control ID");
                return;
            }

            String mrn;
            try {
                mrn = PatientIdentifiers.resolveMrn(message).orElse(null);
            } catch (HL7Exception e) {
                mrn = null;
            }
            if (mrn == null) {
                log.warn("Message #{}.{} ({}) in {} has no PID-3 identifier; it will be keyed by tracking ID",
                        sequence, patientSequence, controlId, sourceName);
            }

            String messageType = isBlank(triggerEvent) ? messageCode : messageCode + "^" + triggerEvent;
            Hl7PatientMessage patientMessage = new Hl7PatientMessage(
                    trackingIdFor(sourceName, sequence, patientSequence, payload),
                    sourceName, sequence, patientSequence, controlId, messageType, mrn, payload);

            patientEvents++;
            log.debug("Isolated {} message #{}.{} control ID {} -> tracking ID {}",
                    messageType, sequence, patientSequence, controlId, patientMessage.trackingId());
            onPatientMessage.accept(patientMessage);
        }

        private void reject(int sequence, int lineNumber, String raw, String reason) {
            rejected++;
            try {
                onRejected.accept(new RejectedHl7Message(sourceName, sequence, lineNumber, reason, raw));
            } catch (RuntimeException e) {
                // A failing reject sink must not abort the file; the main log still records the problem.
                log.error("Reject handler failed for message #{} at line {} of {}", sequence, lineNumber, sourceName, e);
            }
        }
    }

    /**
     * Cheap pre-parse checks that catch line noise, truncation and binary garbage which HAPI would
     * otherwise silently absorb as non-standard segments.
     */
    private static Optional<String> findStructuralDefect(List<String> segments) {
        String msh = segments.get(0);
        if (msh.length() < MIN_MSH_LENGTH) {
            return Optional.of("MSH segment is truncated");
        }
        char fieldSeparator = msh.charAt(3);
        for (int i = 1; i < segments.size(); i++) {
            String segment = segments.get(i);
            String id = segment.length() >= 3 ? segment.substring(0, 3) : segment;
            if (!SEGMENT_ID.matcher(id).matches()) {
                return Optional.of("Invalid segment identifier '" + safeId(id) + "' at segment " + (i + 1));
            }
            if (segment.length() > 3 && segment.charAt(3) != fieldSeparator) {
                return Optional.of("Segment " + (i + 1) + " (" + id + ") is not followed by the field separator");
            }
        }
        return Optional.empty();
    }

    /**
     * Splits a message into one segment list per PID group. Segments before the first PID form the shared
     * header copied into every derived message; each PID owns every segment up to the next PID.
     */
    private static List<List<String>> groupByPatient(List<String> segments) {
        List<Integer> pidPositions = new ArrayList<>();
        for (int i = 0; i < segments.size(); i++) {
            if (PATIENT_SEGMENT.equals(segments.get(i).substring(0, 3))) {
                pidPositions.add(i);
            }
        }
        if (pidPositions.size() <= 1) {
            return List.of(segments);
        }

        List<String> header = segments.subList(0, pidPositions.get(0));
        List<List<String>> groups = new ArrayList<>(pidPositions.size());
        for (int p = 0; p < pidPositions.size(); p++) {
            int from = pidPositions.get(p);
            int to = p + 1 < pidPositions.size() ? pidPositions.get(p + 1) : segments.size();
            List<String> group = new ArrayList<>(header);
            group.addAll(segments.subList(from, to));
            groups.add(group);
        }
        return groups;
    }

    private static String terserGet(Message message, String path) {
        try {
            return new Terser(message).get(path);
        } catch (HL7Exception e) {
            return null;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** Segment IDs are echoed into logs; keep only printable ASCII so binary garbage cannot pollute them. */
    private static String safeId(String id) {
        return id.replaceAll("[^\\x20-\\x7E]", "?");
    }
}
