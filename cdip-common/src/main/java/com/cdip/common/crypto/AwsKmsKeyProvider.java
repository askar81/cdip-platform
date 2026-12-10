package com.cdip.common.crypto;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.kms.KmsClient;
import software.amazon.awssdk.services.kms.model.DataKeySpec;
import software.amazon.awssdk.services.kms.model.DecryptRequest;
import software.amazon.awssdk.services.kms.model.GenerateDataKeyRequest;
import software.amazon.awssdk.services.kms.model.GenerateDataKeyResponse;

/**
 * Production {@link KmsKeyProvider} backed by AWS KMS. {@code keyId} is the key id or ARN from
 * {@code tenant_config.kms_key_id}; the KMS key itself never leaves KMS.
 * <p>
 * HMAC secrets are not a native KMS object, so each tenant gets its own symmetric data key
 * (alias {@code cdip-hmac-key-alias-prefix<tenantId>}, see constructor) generated once and kept in
 * memory for the life of the process; this avoids a network round trip per message while still
 * never persisting the secret outside KMS-protected memory.
 */
public final class AwsKmsKeyProvider implements KmsKeyProvider {

    private final KmsClient kmsClient;
    private final String hmacKeyAliasPrefix;
    private final Map<String, byte[]> hmacSecretCache = new ConcurrentHashMap<>();

    public AwsKmsKeyProvider(KmsClient kmsClient, String hmacKeyAliasPrefix) {
        this.kmsClient = kmsClient;
        this.hmacKeyAliasPrefix = hmacKeyAliasPrefix;
    }

    @Override
    public DataKeyPair generateDataKey(String keyId) {
        GenerateDataKeyResponse response = kmsClient.generateDataKey(GenerateDataKeyRequest.builder()
                .keyId(keyId)
                .keySpec(DataKeySpec.AES_256)
                .build());
        return new DataKeyPair(response.plaintext().asByteArray(), response.ciphertextBlob().asByteArray());
    }

    @Override
    public byte[] decryptDataKey(String keyId, byte[] encryptedDataKey) {
        return kmsClient.decrypt(DecryptRequest.builder()
                        .keyId(keyId)
                        .ciphertextBlob(SdkBytes.fromByteArray(encryptedDataKey))
                        .build())
                .plaintext()
                .asByteArray();
    }

    @Override
    public byte[] hmacSecret(String tenantId) {
        return hmacSecretCache.computeIfAbsent(tenantId, this::generateHmacSecret);
    }

    private byte[] generateHmacSecret(String tenantId) {
        GenerateDataKeyResponse response = kmsClient.generateDataKey(GenerateDataKeyRequest.builder()
                .keyId(hmacKeyAliasPrefix + tenantId)
                .keySpec(DataKeySpec.AES_256)
                .build());
        return response.plaintext().asByteArray();
    }
}
