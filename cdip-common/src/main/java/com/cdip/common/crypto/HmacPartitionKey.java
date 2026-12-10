package com.cdip.common.crypto;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Builds the Kafka partition key: {@code tenantId + facilityId + HMAC-SHA256(MRN)}. The HMAC
 * secret comes from KMS (per tenant), so the key routes events for one patient to one partition
 * without a plain hash of the MRN ever appearing in broker logs or tooling.
 */
public final class HmacPartitionKey {

    private HmacPartitionKey() {
    }

    public static String build(KmsKeyProvider kms, String tenantId, String facilityId, String mrn) {
        byte[] secret = kms.hmacSecret(tenantId);
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            byte[] digest = mac.doFinal(mrn.getBytes(StandardCharsets.UTF_8));
            return tenantId + facilityId + HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is mandated by the JDK spec", e);
        }
    }
}
