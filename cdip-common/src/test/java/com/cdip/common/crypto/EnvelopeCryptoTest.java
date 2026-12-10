package com.cdip.common.crypto;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EnvelopeCryptoTest {

    private final EnvelopeCrypto crypto = new EnvelopeCrypto();

    @Test
    void encryptsAndDecryptsTheBody() {
        KmsKeyProvider kms = new LocalKmsKeyProvider("unit-test-master-secret".getBytes(StandardCharsets.UTF_8));
        byte[] plaintext = "{\"patient\":{\"mrn\":\"MRN1\"}}".getBytes(StandardCharsets.UTF_8);

        EncryptedBody encrypted = crypto.encrypt(kms, "tenant-a-key", plaintext);
        assertThat(encrypted.ciphertext()).isNotEqualTo(plaintext);

        byte[] decrypted = crypto.decrypt(kms, encrypted);
        assertThat(decrypted).isEqualTo(plaintext);
    }

    @Test
    void twoProcessesSharingTheSameMasterSecretCanDecryptEachOthersEvents() {
        byte[] sharedSecret = "shared-across-producer-and-consumer".getBytes(StandardCharsets.UTF_8);
        KmsKeyProvider producerSideKms = new LocalKmsKeyProvider(sharedSecret);
        KmsKeyProvider consumerSideKms = new LocalKmsKeyProvider(sharedSecret);

        byte[] plaintext = "hello".getBytes(StandardCharsets.UTF_8);
        EncryptedBody encrypted = crypto.encrypt(producerSideKms, "tenant-b-key", plaintext);

        assertThat(crypto.decrypt(consumerSideKms, encrypted)).isEqualTo(plaintext);
    }

    @Test
    void aDifferentMasterSecretCannotDecrypt() {
        KmsKeyProvider producerSideKms = new LocalKmsKeyProvider("secret-one".getBytes(StandardCharsets.UTF_8));
        KmsKeyProvider attackerKms = new LocalKmsKeyProvider("secret-two".getBytes(StandardCharsets.UTF_8));

        EncryptedBody encrypted = crypto.encrypt(producerSideKms, "tenant-c-key", "secret".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> crypto.decrypt(attackerKms, encrypted)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void hmacPartitionKeyIsStableForTheSameMrnAndDiffersForOthers() {
        KmsKeyProvider kms = new LocalKmsKeyProvider("hmac-test-secret".getBytes(StandardCharsets.UTF_8));

        String keyA1 = HmacPartitionKey.build(kms, "tenant-1", "facility-1", "MRN100");
        String keyA2 = HmacPartitionKey.build(kms, "tenant-1", "facility-1", "MRN100");
        String keyB = HmacPartitionKey.build(kms, "tenant-1", "facility-1", "MRN200");

        assertThat(keyA1).isEqualTo(keyA2).startsWith("tenant-1facility-1").doesNotContain("MRN100");
        assertThat(keyB).isNotEqualTo(keyA1);
    }
}
