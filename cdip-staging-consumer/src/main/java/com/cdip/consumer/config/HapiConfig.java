package com.cdip.consumer.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.cdip.common.Hl7Contexts;

import ca.uhn.hl7v2.HapiContext;

@Configuration(proxyBeanMethods = false)
public class HapiConfig {

    @Bean(destroyMethod = "close")
    public HapiContext hapiContext() {
        return Hl7Contexts.newLenientContext();
    }
}
