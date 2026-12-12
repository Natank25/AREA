package io.github.natank25.backend.api.connections;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("api")
public class ConnectionTokenEncryption {

    private static final int NONCE_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ConnectionOAuthProperties properties;

    public ConnectionTokenEncryption(ConnectionOAuthProperties properties) {
        this.properties = properties;
    }

    public byte[] encrypt(byte[] plaintext) {
        byte[] nonce = new byte[NONCE_LENGTH];
        RANDOM.nextBytes(nonce);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    new SecretKeySpec(properties.encryptionKeyBytes(), "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            byte[] ciphertext = cipher.doFinal(plaintext);
            byte[] encrypted = Arrays.copyOf(nonce, nonce.length + ciphertext.length);
            System.arraycopy(ciphertext, 0, encrypted, nonce.length, ciphertext.length);
            return encrypted;
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not encrypt service credentials", exception);
        }
    }

    public byte[] decrypt(byte[] encrypted) {
        if (encrypted.length <= NONCE_LENGTH) {
            throw new IllegalStateException("Encrypted service credential is invalid");
        }
        byte[] nonce = Arrays.copyOf(encrypted, NONCE_LENGTH);
        byte[] ciphertext = Arrays.copyOfRange(encrypted, NONCE_LENGTH, encrypted.length);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.DECRYPT_MODE,
                    new SecretKeySpec(properties.encryptionKeyBytes(), "AES"),
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce));
            return cipher.doFinal(ciphertext);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("Could not decrypt service credentials", exception);
        }
    }
}
