package com.cdip.producer.adapter.hl7;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.StringReader;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import ca.uhn.hl7v2.HL7Exception;
import ca.uhn.hl7v2.HapiContext;
import ca.uhn.hl7v2.model.Message;
import ca.uhn.hl7v2.parser.PipeParser;

import com.cdip.common.event.CanonicalEvent;
import com.cdip.common.event.SourceFormat;
import com.cdip.producer.adapter.AdapterContext;
import com.cdip.producer.adapter.AdapterOutcome;
import com.cdip.producer.adapter.AdapterRejection;
import com.cdip.producer.adapter.FormatAdapter;
import com.cdip.producer.split.Hl7BatchSplitter;
import com.cdip.producer.split.Hl7PatientMessage;
import com.cdip.producer.split.RejectedHl7Message;

/**
 * STR-01..04 (HL7 v2): delegates file/patient-group splitting to {@link Hl7BatchSplitter}, which
 * already enforces a well-formed MSH (STR-01), consistent segment structure (STR-02), a message
 * HAPI itself can parse (STR-03), and the MSH-9/MSH-10 header fields every downstream rule needs
 * (STR-04); this class re-parses each surviving message to build its canonical {@code Body}
 * ({@link Hl7CanonicalMapper}) and translates a split-time rejection into the matching STR rule id.
 */
public final class Hl7Adapter implements FormatAdapter {

    private final Hl7BatchSplitter splitter;
    private final PipeParser parser;
    private final Hl7CanonicalMapper mapper = new Hl7CanonicalMapper();

    public Hl7Adapter(Hl7BatchSplitter splitter, HapiContext hapiContext) {
        this.splitter = splitter;
        this.parser = hapiContext.getPipeParser();
    }

    @Override
    public SourceFormat format() {
        return SourceFormat.HL7V2;
    }

    @Override
    public AdapterOutcome adapt(byte[] content, AdapterContext context) {
        List<CanonicalEvent> events = new ArrayList<>();
        List<AdapterRejection> rejections = new ArrayList<>();
        String text = new String(content, java.nio.charset.StandardCharsets.UTF_8);

        try (BufferedReader reader = new BufferedReader(new StringReader(text))) {
            splitter.split(context.sourceFileId(), reader,
                    patientMessage -> toCanonicalEvent(patientMessage, context, events, rejections),
                    rejected -> rejections.add(toRejection(rejected)));
        } catch (IOException e) {
            throw new UncheckedIOException("Reading in-memory HL7 content should never fail", e);
        }
        return new AdapterOutcome(List.copyOf(events), List.copyOf(rejections));
    }

    private void toCanonicalEvent(Hl7PatientMessage patientMessage, AdapterContext context,
            List<CanonicalEvent> events, List<AdapterRejection> rejections) {
        String recordRef = patientMessage.messageSequence() + "." + patientMessage.patientSequence();
        try {
            Message message = parser.parse(patientMessage.payload());
            events.add(mapper.map(message, context, patientMessage.trackingId(), recordRef));
        } catch (HL7Exception e) {
            // The splitter already parsed this payload once to validate it (STR-01..04); a failure
            // here would mean the canonical mapper itself is broken, not the message.
            rejections.add(new AdapterRejection("STR-03", recordRef,
                    "Canonical mapping failed: " + e.getClass().getSimpleName(), patientMessage.payload()));
        }
    }

    private static AdapterRejection toRejection(RejectedHl7Message rejected) {
        String recordRef = rejected.messageSequence() + "@L" + rejected.lineNumber();
        return new AdapterRejection(classify(rejected.reason()), recordRef, rejected.reason(), rejected.rawContent());
    }

    /** The splitter's reject reasons are free text (section 3 predates STR rule ids); this is a
     * best-effort classification of them, not a change to how the splitter itself decides to reject. */
    private static String classify(String reason) {
        if (reason.contains("MSH segment is truncated")) {
            return "STR-01";
        }
        if (reason.contains("message type") || reason.contains("control ID")) {
            return "STR-04";
        }
        if (reason.contains("HAPI parse failure") || reason.contains("could not be rebuilt")) {
            return "STR-03";
        }
        return "STR-02";
    }
}
