package com.cdip.common.crypto;

/**
 * Source of envelope-encryption data keys and HMAC secrets, backed by a real or local KMS.
 * <p>
 * Envelope encryption: {@link #generateDataKey(String)} returns a fresh plaintext data key plus
 * that same key encrypted under the tenant's KMS key; the plaintext key encrypts one event body
 * and is then discarded, while the encrypted key travels with the event so
 * {@link #decryptDataKey(String, byte[])} can recover it later. The KMS key itself never leaves
 * the KMS.
 */
public interface KmsKeyProvider {

    /**
     * @param keyId the tenant's KMS key id ({@code tenant_config.kms_key_id})
     * @return a fresh 256-bit data key, plaintext and wrapped
     */
    DataKeyPair generateDataKey(String keyId);

    /**
     * @param keyId          the KMS key id the data key was wrapped under
     * @param encryptedDataKey the wrapped key, as produced by {@link #generateDataKey(String)}
     * @return the plaintext data key
     */
    byte[] decryptDataKey(String keyId, byte[] encryptedDataKey);

    /**
     * The HMAC-SHA256 secret used to build the Kafka partition key
     * ({@code tenantId + facilityId + HMAC-SHA256(MRN)}). Held in KMS, never logged or persisted
     * outside it.
     *
     * @param tenantId tenant the secret belongs to
     */
    byte[] hmacSecret(String tenantId);

    /** Plaintext data key and its KMS-encrypted form, returned together so the caller can use one and ship the other. */
    record DataKeyPair(byte[] plaintext, byte[] encrypted) {
    }
}
