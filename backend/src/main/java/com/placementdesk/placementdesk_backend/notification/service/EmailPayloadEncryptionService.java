package com.placementdesk.placementdesk_backend.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;

@Service
public class EmailPayloadEncryptionService {

    private static final String AES = "AES";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH_BITS = 128;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${PLACEMENTDESK_EMAIL_ENCRYPTION_KEY:}")
    private String base64Key;

    public String encrypt(String plainPayload) {
        try {
            byte[] iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(
                Cipher.ENCRYPT_MODE,
                secretKey(),
                new GCMParameterSpec(TAG_LENGTH_BITS, iv)
            );

            byte[] encryptedBytes = cipher.doFinal(
                plainPayload.getBytes(StandardCharsets.UTF_8)
            );

            return "v1:"
                + Base64.getEncoder().encodeToString(iv)
                + ":"
                + Base64.getEncoder().encodeToString(encryptedBytes);

        } catch (Exception exception) {
            throw new IllegalStateException(
                "Unable to encrypt email payload",
                exception
            );
        }
    }

    public String decrypt(String encryptedPayload) {
        try {
            String[] parts = encryptedPayload.split(":", 3);

            if (parts.length != 3 || !"v1".equals(parts[0])) {
                throw new IllegalArgumentException(
                    "Unsupported encrypted payload format"
                );
            }

            byte[] iv = Base64.getDecoder().decode(parts[1]);
            byte[] cipherText = Base64.getDecoder().decode(parts[2]);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey(),
                new GCMParameterSpec(TAG_LENGTH_BITS, iv)
            );

            byte[] plainBytes = cipher.doFinal(cipherText);

            return new String(
                plainBytes,
                StandardCharsets.UTF_8
            );

        } catch (Exception exception) {
            throw new IllegalStateException(
                "Unable to decrypt email payload",
                exception
            );
        }
    }

    private SecretKeySpec secretKey() {
        if (base64Key == null || base64Key.isBlank()) {
            throw new IllegalStateException(
                "Missing PLACEMENTDESK_EMAIL_ENCRYPTION_KEY"
            );
        }

        byte[] decodedKey;

        try {
            decodedKey = Base64.getDecoder().decode(base64Key);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                "Email encryption key must be Base64 encoded",
                exception
            );
        }

        if (decodedKey.length != 32) {
            throw new IllegalStateException(
                "Email encryption key must decode to exactly 32 bytes"
            );
        }

        return new SecretKeySpec(decodedKey, AES);
    }
}
