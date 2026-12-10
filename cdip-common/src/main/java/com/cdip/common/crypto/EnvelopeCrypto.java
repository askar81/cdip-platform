package com.cdip.common.crypto;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * AES-256-GCM body encryption/decryption using a plaintext data key obtained from a
 * {@link KmsKeyProvider}. Stateless and thread-safe; holds no key material between calls.
 */
public final class EnvelopeCrypto {

    private static final String CIPHER = "AES/GCM/NoPadding";
    private static final int GCM_TAG_BITS = 128;
    private static final int NONCE_BYTES = 12;

    private final SecureRandom random = new SecureRandom();

    /**
     * Encrypts {@code plaintext} (the normalised canonical JSON body) with a fresh data key from
     * {@code kms}, and returns everything needed to decrypt it later.
     */
    public EncryptedBody encrypt(KmsKeyProvider kms, String keyId, byte[] plaintext) {
        KmsKeyProvider.DataKeyPair dataKey = kms.generateDataKey(keyId);
        try {
            byte[] nonce = new byte[NONCE_BYTES];
            random.nextBytes(nonce);

            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(dataKey.plaintext(), "AES"),
                    new GCMParameterSpec(GCM_TAG_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(plaintext);

            return new EncryptedBody(keyId,
                    Base64.getEncoder().encodeToString(dataKey.encrypted()),
                    Base64.getEncoder().encodeToString(nonce),
                    Base64.getEncoder().encodeToString(ciphertext));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to encrypt event body", e);
        } finally {
            java.util.Arrays.fill(dataKey.plaintext(), (byte) 0);
        }
    }

    /** Recovers the plaintext canonical JSON body. Only the Staging service should call this. */
    public byte[] decrypt(KmsKeyProvider kms, EncryptedBody body) {
        byte[] dataKey = kms.decryptDataKey(body.keyId(), Base64.getDecoder().decode(body.encryptedDataKey()));
        try {
            Cipher cipher = Cipher.getInstance(CIPHER);
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(dataKey, "AES"),
                    new GCMParameterSpec(GCM_TAG_BITS, Base64.getDecoder().decode(body.nonce())));
            return cipher.doFinal(Base64.getDecoder().decode(body.ciphertext()));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to decrypt event body for key " + body.keyId(), e);
        } finally {
            java.util.Arrays.fill(dataKey, (byte) 0);
        }
    }
}
