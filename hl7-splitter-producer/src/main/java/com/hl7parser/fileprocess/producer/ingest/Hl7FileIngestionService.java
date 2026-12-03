package com.hl7parser.fileprocess.producer.ingest;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.kafka.support.SendResult;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.hl7parser.fileprocess.producer.config.Hl7ProducerProperties;
import com.hl7parser.fileprocess.producer.publish.Hl7KafkaPublisher;
import com.hl7parser.fileprocess.producer.split.Hl7BatchSplitter;
import com.hl7parser.fileprocess.producer.split.SplitSummary;

import jakarta.annotation.PostConstruct;

/**
 * Polls the inbound directory and drives each batch file through split, publish and archive.
 * <p>
 * File lifecycle: {@code inbound -> processing -> archive}, or {@code -> error} if Kafka does not acknowledge
 * every message. The move into {@code processing} is atomic, so several producer instances can share one
 * inbound directory without double-processing a file.
 * <p>
 * Client folders: a file in {@code inbound/<CLIENT>/} (e.g. {@code incoming/DEMO}) belongs to that RCM client.
 * Its messages carry the {@code hl7-client-code} header, and it moves through {@code processing/<CLIENT>},
 * {@code archive/<CLIENT>} or {@code error/<CLIENT>}.
 * <p>
 * Delivery is at-least-once: a file is archived only after every send is acknowledged ({@code acks=all},
 * idempotent producer). A crash or broker failure means the file is published again later; tracking IDs are
 * deterministic, so the consumer discards the duplicates.
 */
@Service
public class Hl7FileIngestionService {

    private static final Logger log = LoggerFactory.getLogger(Hl7FileIngestionService.class);
    private static final String MDC_SOURCE_FILE = "sourceFile";
    /** Client folder names are RCM client codes. */
    private static final Pattern CLIENT_CODE = Pattern.compile("^[A-Z0-9]{2,10}$");

    private final Hl7BatchSplitter splitter;
    private final Hl7KafkaPublisher publisher;
    private final RejectedMessageQuarantine quarantine;
    private final Hl7ProducerProperties.Ingest ingest;
    private final Duration publishTimeout;

    public Hl7FileIngestionService(Hl7BatchSplitter splitter,
                                   Hl7KafkaPublisher publisher,
                                   RejectedMessageQuarantine quarantine,
                                   Hl7ProducerProperties properties) {
        this.splitter = splitter;
        this.publisher = publisher;
        this.quarantine = quarantine;
        this.ingest = properties.ingest();
        this.publishTimeout = properties.kafka().publishTimeout();
    }

    /**
     * Runs before the scheduler starts: creates the working directories and requeues files a previous
     * run left in {@code processing} (crash or kill mid-file).
     */
    @PostConstruct
    void prepareDirectories() {
        try {
            for (Path dir : List.of(ingest.inboundDir(), ingest.processingDir(), ingest.archiveDir(), ingest.errorDir())) {
                Files.createDirectories(dir);
            }
            // Interrupted files go back where they came from: processing/x.hl7 -> inbound, processing/DEMO/x.hl7 -> inbound/DEMO.
            try (DirectoryStream<Path> leftovers = Files.newDirectoryStream(ingest.processingDir())) {
                for (Path entry : leftovers) {
                    if (Files.isDirectory(entry)) {
                        try (DirectoryStream<Path> clientFiles = Files.newDirectoryStream(entry)) {
                            for (Path file : clientFiles) {
                                log.warn("Requeuing interrupted file {}/{} from a previous run", entry.getFileName(), file.getFileName());
                                move(file, Files.createDirectories(ingest.inboundDir().resolve(entry.getFileName())));
                            }
                        }
                    } else {
                        log.warn("Requeuing interrupted file {} from a previous run", entry.getFileName());
                        move(entry, ingest.inboundDir());
                    }
                }
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot prepare HL7 working directories", e);
        }
        log.info("Watching {} and its client folders for '{}' (min file age {})", ingest.inboundDir().toAbsolutePath(),
                ingest.fileGlob(), ingest.minFileAge());
    }

    /**
     * A file to process. {@code clientCode} is set for files dropped in a client folder (inbound/DEMO/x.hl7): the
     * folder name is the RCM client code, and it decides the client instead of the sending facility (MSH-4).
     */
    record InboundFile(Path path, String clientCode) {
    }

    @Scheduled(fixedDelayString = "${hl7.ingest.poll-interval-ms:5000}")
    public void pollInbound() {
        List<InboundFile> candidates = new ArrayList<>();
        try {
            addReadyFiles(ingest.inboundDir(), null, candidates);
            try (DirectoryStream<Path> dirs = Files.newDirectoryStream(ingest.inboundDir(), Files::isDirectory)) {
                for (Path dir : dirs) {
                    if (isWorkingDir(dir)) {
                        continue;
                    }
                    String clientCode = dir.getFileName().toString().trim().toUpperCase(Locale.ROOT);
                    if (!CLIENT_CODE.matcher(clientCode).matches()) {
                        log.debug("Ignoring folder {}: not a client code (2-10 letters or digits)", dir.getFileName());
                        continue;
                    }
                    addReadyFiles(dir, clientCode, candidates);
                }
            }
        } catch (IOException e) {
            log.error("Cannot list inbound directory {}", ingest.inboundDir(), e);
            return;
        }
        candidates.sort(Comparator.comparing((InboundFile f) -> f.path().getFileName().toString())
                .thenComparing((f) -> String.valueOf(f.clientCode())));
        candidates.forEach(this::processFile);
    }

    private void addReadyFiles(Path dir, String clientCode, List<InboundFile> into) throws IOException {
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, ingest.fileGlob())) {
            for (Path file : stream) {
                if (isReady(file)) {
                    into.add(new InboundFile(file, clientCode));
                }
            }
        }
    }

    /** processing / archive / error may live inside the inbound folder; they are not client folders. */
    private boolean isWorkingDir(Path dir) {
        Path abs = dir.toAbsolutePath().normalize();
        return Stream.of(ingest.processingDir(), ingest.archiveDir(), ingest.errorDir())
                .anyMatch((d) -> d.toAbsolutePath().normalize().equals(abs));
    }

    /** processing/archive/error, or its client subfolder for files from a client folder. */
    private static Path workDir(Path base, String clientCode) throws IOException {
        return (clientCode == null) ? base : Files.createDirectories(base.resolve(clientCode));
    }

    void processFile(InboundFile inbound) {
        String clientCode = inbound.clientCode();
        Path claimed;
        try {
            workDir(ingest.errorDir(), clientCode); // quarantine files for the client go here
            claimed = claim(inbound.path(), workDir(ingest.processingDir(), clientCode));
        } catch (IOException e) {
            log.debug("Could not claim {}; another instance probably owns it", inbound.path(), e);
            return;
        }

        // Client files are named CLIENT/file in logs, source_file and tracking IDs.
        String fileName = (clientCode == null) ? claimed.getFileName().toString()
                : clientCode + "/" + claimed.getFileName();
        MDC.put(MDC_SOURCE_FILE, fileName);
        long startedNanos = System.nanoTime();
        List<CompletableFuture<SendResult<String, String>>> pending = new ArrayList<>();
        try {
            log.info("Processing HL7 batch file {} ({} bytes)", fileName, Files.size(claimed));

            SplitSummary summary;
            try (BufferedReader reader = openReader(claimed)) {
                summary = splitter.split(fileName, reader,
                        message -> pending.add(publisher.publish(message, clientCode)),
                        quarantine::record);
            }
            awaitAcknowledgements(fileName, pending);

            Path archived = move(claimed, workDir(ingest.archiveDir(), clientCode));
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedNanos);
            log.info("Completed {} in {} ms: {} messages read, {} patient events published, {} rejected -> {}",
                    fileName, elapsedMs, summary.messagesRead(), summary.patientEvents(), summary.rejected(),
                    archived.getFileName());
            if (summary.rejected() > 0 || summary.batchCountMismatch()) {
                log.warn("{} finished with {} rejects{}; see {}", fileName, summary.rejected(),
                        summary.batchCountMismatch() ? " and a BTS count mismatch" : "", ingest.errorDir());
            }
        } catch (IOException | RuntimeException e) {
            log.error("Failed to process {} after queueing {} sends; moving it to the error directory. "
                    + "Re-dropping it into inbound is safe because tracking IDs are deterministic",
                    fileName, pending.size(), e);
            moveQuietly(claimed, (clientCode == null) ? ingest.errorDir() : ingest.errorDir().resolve(clientCode));
        } finally {
            MDC.remove(MDC_SOURCE_FILE);
        }
    }

    private void awaitAcknowledgements(String fileName, List<CompletableFuture<SendResult<String, String>>> pending) {
        try {
            CompletableFuture.allOf(pending.toArray(new CompletableFuture<?>[0]))
                    .get(publishTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new Hl7PublishException("Interrupted while awaiting Kafka acknowledgements for " + fileName, e);
        } catch (ExecutionException | TimeoutException e) {
            throw new Hl7PublishException("Kafka did not acknowledge all " + pending.size()
                    + " messages of " + fileName, e);
        }
    }

    /** Decodes with replacement so a stray invalid byte becomes U+FFFD instead of aborting the file. */
    private BufferedReader openReader(Path file) throws IOException {
        CharsetDecoder decoder = ingest.charset().newDecoder()
                .onMalformedInput(CodingErrorAction.REPLACE)
                .onUnmappableCharacter(CodingErrorAction.REPLACE);
        return new BufferedReader(new InputStreamReader(Files.newInputStream(file), decoder));
    }

    private boolean isReady(Path file) {
        try {
            return Files.isRegularFile(file)
                    && Files.getLastModifiedTime(file).toInstant().isBefore(Instant.now().minus(ingest.minFileAge()));
        } catch (IOException e) {
            return false;
        }
    }

    private static Path claim(Path inboundFile, Path processingDir) throws IOException {
        Path target = processingDir.resolve(inboundFile.getFileName());
        return Files.move(inboundFile, target, StandardCopyOption.ATOMIC_MOVE);
    }

    private static Path move(Path file, Path targetDir) throws IOException {
        Path target = uniqueTarget(targetDir, file.getFileName().toString());
        try {
            return Files.move(file, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            return Files.move(file, target);
        }
    }

    private static void moveQuietly(Path file, Path targetDir) {
        try {
            move(file, targetDir);
        } catch (IOException e) {
            log.error("Could not move {} to {}; it stays in processing and is requeued on restart",
                    file.getFileName(), targetDir, e);
        }
    }

    /** Daily feeds often reuse a file name; never overwrite an archived or failed file. */
    private static Path uniqueTarget(Path dir, String fileName) {
        Path target = dir.resolve(fileName);
        return Files.exists(target) ? dir.resolve(fileName + "." + System.currentTimeMillis()) : target;
    }
}
