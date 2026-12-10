package com.cdip.producer.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.cdip.common.crypto.AwsKmsKeyProvider;
import com.cdip.common.crypto.KmsKeyProvider;
import com.cdip.common.crypto.LocalKmsKeyProvider;

import software.amazon.awssdk.services.kms.KmsClient;

/**
 * Wires the {@link KmsKeyProvider} used for PHI envelope encryption and the Kafka HMAC key
 * (section 6). {@code cdip.kms.provider=local} (the default) needs no AWS access and is safe for
 * dev/demo/tests; set it to {@code aws} and provide credentials for production.
 */
@Configuration(proxyBeanMethods = false)
public class KmsConfig {

    @ConfigurationProperties(prefix = "cdip.kms")
    public record KmsProperties(String provider, Aws aws) {
        public record Aws(String hmacKeyAliasPrefix) {
        }
    }

    @Bean
    public KmsKeyProvider kmsKeyProvider(KmsProperties properties) {
        if ("aws".equalsIgnoreCase(properties.provider())) {
            return new AwsKmsKeyProvider(KmsClient.create(), properties.aws().hmacKeyAliasPrefix());
        }
        return new LocalKmsKeyProvider();
    }
}
