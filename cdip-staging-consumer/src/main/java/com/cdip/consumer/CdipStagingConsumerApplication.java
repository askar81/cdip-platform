package com.cdip.consumer;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CdipStagingConsumerApplication {

    public static void main(String[] args) {
        // Every timestamp is stored as TIMESTAMPTZ/UTC; forcing the JVM default here (before any
        // JDBC connection is opened) means the Postgres driver's session TimeZone negotiation
        // never depends on the host's local zone, which on some hosts uses a legacy zone id
        // (e.g. "Asia/Calcutta") that PostgreSQL's bundled tzdata rejects outright.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(CdipStagingConsumerApplication.class, args);
    }
}
