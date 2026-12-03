package com.hl7parser.fileprocess.consumer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class Hl7StagingConsumerApplication {

    public static void main(String[] args) {
        SpringApplication.run(Hl7StagingConsumerApplication.class, args);
    }
}
