package com.cdip.producer;

import java.util.TimeZone;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class CdipProducerApplication {

    public static void main(String[] args) {
        // See CdipStagingConsumerApplication.main: forces UTC before any JDBC connection is
        // opened so the Postgres driver's session TimeZone negotiation cannot fail on a host
        // whose local zone id (e.g. "Asia/Calcutta") PostgreSQL's bundled tzdata rejects.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        SpringApplication.run(CdipProducerApplication.class, args);
    }
}
