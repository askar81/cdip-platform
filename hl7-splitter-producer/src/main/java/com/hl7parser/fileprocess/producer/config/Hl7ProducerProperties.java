package com.hl7parser.fileprocess.producer.config;

import java.nio.charset.Charset;
import java.nio.file.Path;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Typed binding for the {@code hl7.*} block in application.yml.
 */
@ConfigurationProperties(prefix = "hl7")
public record Hl7ProducerProperties(Kafka kafka, Ingest ingest) {

    /**
     * @param topic             target topic for single-patient events
     * @param partitions        partition count used when the topic is auto-provisioned
     * @param replicationFactor replication factor used when the topic is auto-provisioned
     * @param publishTimeout    max wait for broker acknowledgements of one file before it is failed
     */
    public record Kafka(String topic, int partitions, short replicationFactor, Duration publishTimeout) {
    }

    /**
     * @param inboundDir    directory upstream systems drop batch files into
     * @param processingDir files are atomically moved here while being processed (claim)
     * @param archiveDir    fully published files
     * @param errorDir      files that failed to publish, plus per-file reject logs and quarantined messages
     * @param fileGlob      glob selecting candidate files in the inbound directory
     * @param minFileAge    files modified more recently than this are assumed still being written
     * @param charset       character set of inbound files
     */
    public record Ingest(Path inboundDir,
                         Path processingDir,
                         Path archiveDir,
                         Path errorDir,
                         String fileGlob,
                         Duration minFileAge,
                         Charset charset) {
    }
}
