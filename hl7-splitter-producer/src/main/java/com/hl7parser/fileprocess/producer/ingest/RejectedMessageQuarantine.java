package com.hl7parser.fileprocess.producer.ingest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.OffsetDateTime;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import com.hl7parser.fileprocess.producer.config.Hl7ProducerProperties;
import com.hl7parser.fileprocess.producer.split.RejectedHl7Message;

/**
 * File-based error log for malformed HL7 content. For every source file with rejects, two files are
 * written to the error directory:
 * <ul>
 *   <li>{@code <file>.errors.log} - one tab-separated line per reject: timestamp, message #, line, reason</li>
 *   <li>{@code <file>.rejected.hl7} - the rejected messages themselves, ready to fix and re-drop into inbound</li>
 * </ul>
 * The application log gets the reason and position only. Raw HL7 (PHI) goes only to the error directory,
 * which should have the same access controls as the inbound feed.
 * <p>
 * This class never throws: a failure to write the error log is logged and processing continues.
 */
@Component
public class RejectedMessageQuarantine {

    private static final Logger log = LoggerFactory.getLogger(RejectedMessageQuarantine.class);

    private final Path errorDir;

    public RejectedMessageQuarantine(Hl7ProducerProperties properties) {
        this.errorDir = properties.ingest().errorDir();
        try {
            Files.createDirectories(errorDir);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create error directory " + errorDir, e);
        }
    }

    public synchronized void record(RejectedHl7Message rejected) {
        log.warn("Rejected HL7 content in {} (message #{}, line {}): {}",
                rejected.sourceFile(), rejected.messageSequence(), rejected.lineNumber(), rejected.reason());
        try {
            String entry = String.format("%s\tmessage=%d\tline=%d\treason=%s%n",
                    OffsetDateTime.now(), rejected.messageSequence(), rejected.lineNumber(), rejected.reason());
            Files.writeString(errorDir.resolve(rejected.sourceFile() + ".errors.log"), entry,
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            Files.writeString(errorDir.resolve(rejected.sourceFile() + ".rejected.hl7"), rejected.rawContent() + "\r\n",
                    StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            log.error("Could not write quarantine files for {} message #{}",
                    rejected.sourceFile(), rejected.messageSequence(), e);
        }
    }
}
