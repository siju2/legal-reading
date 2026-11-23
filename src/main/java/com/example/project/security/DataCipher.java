package com.example.project.security;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/** Versioned AES-256-GCM envelopes with purpose-separated keys. */
public final class DataCipher {
    public static final String PREFIX = "LRG2:";
    public static final String LEGACY_PREFIX = "LRG1:";
    private static final byte[] LEGACY_AAD = "legal-reading/aes-gcm/v1".getBytes(StandardCharsets.US_ASCII);
    private static final String V2_DOMAIN = "legal-reading/aes-gcm/v2/";
    private static final SecureRandom RANDOM = new SecureRandom();
    private DataCipher() {}

    public static Path keyPath() {
        String configured = System.getProperty("legal.crypto.key-file", System.getenv("LEGAL_CRYPTO_KEY_FILE"));
        return configured == null || configured.isBlank()
            ? Path.of(System.getProperty("user.home"), ".legal-reading", "security", "data-key.bin")
            : Path.of(configured);
    }

    private static byte[] masterKey() {
        try {
            byte[] bytes = Files.readAllBytes(keyPath());
            if (bytes.length != 32) {
                Arrays.fill(bytes, (byte) 0);
                throw new IllegalStateException("Encryption key must contain exactly 32 bytes");
            }
            return bytes;
        } catch (java.io.IOException e) {
            throw new IllegalStateException("Encryption key unavailable. Configure LEGAL_CRYPTO_KEY_FILE; never generate a replacement for an existing database.", e);
        }
    }

    private static SecretKeySpec derivedKey(String purpose) {
        byte[] master = masterKey();
        byte[] derived = null;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(master, "HmacSHA256"));
            derived = mac.doFinal((V2_DOMAIN + purpose).getBytes(StandardCharsets.US_ASCII));
            return new SecretKeySpec(derived, "AES");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encryption key derivation failed", e);
        } finally {
            Arrays.fill(master, (byte) 0);
            if (derived != null) Arrays.fill(derived, (byte) 0);
        }
    }

    public static void verifyKey() {
        byte[] bytes = masterKey();
        Arrays.fill(bytes, (byte) 0);
    }

    public static String rememberMeKey() {
        byte[] master = masterKey();
        byte[] bytes = null;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(master, "HmacSHA256"));
            bytes = mac.doFinal("legal-reading/remember-me/v1".getBytes(StandardCharsets.US_ASCII));
            return Base64.getEncoder().encodeToString(bytes);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Remember-me key unavailable", e);
        } finally {
            Arrays.fill(master, (byte) 0);
            if (bytes != null) Arrays.fill(bytes, (byte) 0);
        }
    }

    /** Low-level byte envelope retained for internal callers; new uses should name a purpose. */
    public static byte[] encrypt(byte[] plain) {
        return encryptV2("raw", plain);
    }

    /** Low-level byte envelope retained for internal callers; new uses should name a purpose. */
    public static byte[] decrypt(byte[] envelope) {
        return decryptV2("raw", envelope);
    }

    public static String encryptText(String value) {
        return value == null ? null : PREFIX + Base64.getEncoder().encodeToString(
            encryptV2("database-text", value.getBytes(StandardCharsets.UTF_8)));
    }

    public static String decryptText(String value) {
        if (value == null) return null;
        if (value.startsWith(PREFIX)) {
            return new String(decryptV2("database-text", decodeEnvelope(value)), StandardCharsets.UTF_8);
        }
        if (value.startsWith(LEGACY_PREFIX)) {
            byte[] encoded = Base64.getDecoder().decode(value.substring(LEGACY_PREFIX.length()));
            return new String(decryptLegacy(encoded), StandardCharsets.UTF_8);
        }
        throw new IllegalStateException("Unencrypted data detected: run the offline migration before starting the server");
    }

    public static boolean isEncryptedText(String value) {
        return value != null && (value.startsWith(PREFIX) || value.startsWith(LEGACY_PREFIX));
    }

    public static byte[] encryptFile(byte[] value) {
        return envelope("file", value);
    }

    public static byte[] decryptFile(byte[] value) {
        return decryptFileEnvelope(value, "file");
    }

    public static byte[] encryptRuntimeFile(byte[] value) {
        return envelope("runtime-config", value);
    }

    public static byte[] decryptRuntimeFile(byte[] value) {
        return decryptFileEnvelope(value, "runtime-config");
    }

    private static byte[] envelope(String purpose, byte[] value) {
        String encoded = PREFIX + Base64.getEncoder().encodeToString(encryptV2(purpose, value));
        return encoded.getBytes(StandardCharsets.US_ASCII);
    }

    private static byte[] decryptFileEnvelope(byte[] value, String purpose) {
        String text = new String(value, StandardCharsets.US_ASCII);
        if (text.startsWith(PREFIX)) return decryptV2(purpose, decodeEnvelope(text));
        if (text.startsWith(LEGACY_PREFIX)) {
            byte[] oldPayload = decryptLegacy(decodeEnvelope(text));
            return Base64.getDecoder().decode(new String(oldPayload, StandardCharsets.US_ASCII));
        }
        throw new IllegalStateException("Unencrypted or unsupported encrypted file");
    }

    private static byte[] decodeEnvelope(String value) {
        int prefixLength = value.startsWith(PREFIX) ? PREFIX.length() : LEGACY_PREFIX.length();
        return Base64.getDecoder().decode(value.substring(prefixLength));
    }

    private static byte[] encryptV2(String purpose, byte[] plain) {
        try {
            byte[] nonce = new byte[12];
            RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, derivedKey(purpose), new GCMParameterSpec(128, nonce));
            cipher.updateAAD((V2_DOMAIN + purpose).getBytes(StandardCharsets.US_ASCII));
            byte[] encrypted = cipher.doFinal(plain);
            byte[] result = Arrays.copyOf(nonce, nonce.length + encrypted.length);
            System.arraycopy(encrypted, 0, result, nonce.length, encrypted.length);
            Arrays.fill(encrypted, (byte) 0);
            return result;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encrypted data operation failed", e);
        }
    }

    private static byte[] decryptV2(String purpose, byte[] envelope) {
        if (envelope.length < 28) throw new IllegalArgumentException("Invalid encrypted envelope");
        try {
            byte[] nonce = Arrays.copyOfRange(envelope, 0, 12);
            byte[] payload = Arrays.copyOfRange(envelope, 12, envelope.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, derivedKey(purpose), new GCMParameterSpec(128, nonce));
            cipher.updateAAD((V2_DOMAIN + purpose).getBytes(StandardCharsets.US_ASCII));
            return cipher.doFinal(payload);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encrypted data authentication failed", e);
        }
    }

    private static byte[] decryptLegacy(byte[] envelope) {
        if (envelope.length < 28) throw new IllegalArgumentException("Invalid encrypted envelope");
        byte[] master = masterKey();
        try {
            byte[] nonce = Arrays.copyOfRange(envelope, 0, 12);
            byte[] payload = Arrays.copyOfRange(envelope, 12, envelope.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(master, "AES"), new GCMParameterSpec(128, nonce));
            cipher.updateAAD(LEGACY_AAD);
            return cipher.doFinal(payload);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Encrypted data authentication failed", e);
        } finally {
            Arrays.fill(master, (byte) 0);
        }
    }
}
