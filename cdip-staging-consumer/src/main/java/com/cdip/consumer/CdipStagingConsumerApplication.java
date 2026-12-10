package com.cdip.consumer;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class CdipStagingConsumerApplication {

    public static void main(String[] args) {
        SpringApplication.run(CdipStagingConsumerApplication.class, args);
    }
}
