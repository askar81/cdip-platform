package com.cdip.common.crypto;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Local, dependency-free {@link KmsKeyProvider} for development, demos and the Testcontainers
 * integration test. Every "KMS key" is really an HMAC-derived wrapping key under one master
 * secret, so there is no real KMS to reach.
 * <p>
 * <b>The master secret must be the same value in every process that needs to decrypt data this
 * provider encrypted</b> (the Intake producer wraps; the Staging consumer unwraps). Set
 * {@code cdip.kms.local.master-secret-base64} (or the {@value #MASTER_SECRET_ENV} environment
 * variable) to the same base64 value in both services. Left unset, a well-known demo secret is
 * used and a warning is logged once; never run production traffic that way.
 */
public final class LocalKmsKeyProvider implements KmsKeyProvider {

    private static final Logger log = LoggerFactory.getLogger(LocalKmsKeyProvider.class);
    public static final String MASTER_SECRET_ENV = "CDIP_KMS_LOCAL_MASTER_SECRET";
    private static final byte[] DEMO_MASTER_SECRET =
            "cdip-local-kms-demo-master-secret-DO-NOT-USE-IN-PRODUCTION".getBytes(StandardCharsets.UTF_8);
    private static final int NONCE_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final byte[] masterSecret;
    private final SecureRandom random = new SecureRandom();

    public LocalKmsKeyProvider() {
        this(resolveDefaultSecret());
    }

    public LocalKmsKeyProvider(byte[] masterSecret) {
        this.masterSecret = masterSecret.clone();
    }

    private static byte[] resolveDefaultSecret() {
        String fromEnv = System.getenv(MASTER_SECRET_ENV);
        if (fromEnv != null && !fromEnv.isBlank()) {
            return Base64.getDecoder().decode(fromEnv.trim());
        }
        log.warn("No {} set; using the built-in local KMS demo secret. This is safe only for local "
                + "development, demos and tests where every CDIP process shares this JVM's defaults "
                + "or is explicitly configured with the same secret. Never use the default in production.",
                MASTER_SECRET_ENV);
        return DEMO_MASTER_SECRET;
    }

    @Override
    public DataKeyPair generateDataKey(String keyId) {
        byte[] dataKey = new byte[32];
        random.nextBytes(dataKey);
        return new DataKeyPair(dataKey, wrap(keyId, dataKey));
    }

    @Override
    public byte[] decryptDataKey(String keyId, byte[] encryptedDataKey) {
        return unwrap(keyId, encryptedDataKey);
    }

    @Override
    public byte[] hmacSecret(String tenantId) {
        return deriveKey("hmac:" + tenantId);
    }

    private byte[] wrap(String keyId, byte[] dataKey) {
        byte[] wrappingKey = deriveKey("wrap:" + keyId);
        try {
            byte[] nonce = new byte[NONCE_BYTES];
            random.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(wrappingKey, "AES"),
                    new GCMParameterSpec(GCM_TAG_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(dataKey);
            byte[] packed = new byte[nonce.length + ciphertext.length];
            System.arraycopy(nonce, 0, packed, 0, nonce.length);
            System.arraycopy(ciphertext, 0, packed, nonce.length, ciphertext.length);
            return packed;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to wrap data key for " + keyId, e);
        } finally {
            Arrays.fill(wrappingKey, (byte) 0);
        }
    }

    private byte[] unwrap(String keyId, byte[] packed) {
        byte[] wrappingKey = deriveKey("wrap:" + keyId);
        try {
            byte[] nonce = Arrays.copyOfRange(packed, 0, NONCE_BYTES);
            byte[] ciphertext = Arrays.copyOfRange(packed, NONCE_BYTES, packed.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(wrappingKey, "AES"),
                    new GCMParameterSpec(GCM_TAG_BITS, nonce));
            return cipher.doFinal(ciphertext);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to unwrap data key for " + keyId
                    + " (wrong master secret, or the key was wrapped by a different KMS provider?)", e);
        } finally {
            Arrays.fill(wrappingKey, (byte) 0);
        }
    }

    private byte[] deriveKey(String context) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(masterSecret, "HmacSHA256"));
            return mac.doFinal(context.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is mandated by the JDK spec", e);
        }
    }
}
