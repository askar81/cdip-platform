package com.cdip.common.crypto;

/**
 * The wire form of an encrypted canonical event body: everything the Staging service needs to
 * recover the plaintext, and nothing an attacker without KMS access can use.
 *
 * @param keyId            KMS key id the data key was wrapped under (recorded in the envelope too)
 * @param encryptedDataKey base64 data key, encrypted by KMS
 * @param nonce            base64 AES-GCM nonce (96 bits)
 * @param ciphertext       base64 AES-GCM ciphertext of the canonical JSON body, tag included
 */
public record EncryptedBody(String keyId, String encryptedDataKey, String nonce, String ciphertext) {
}
