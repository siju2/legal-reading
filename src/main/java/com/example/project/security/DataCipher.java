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

/**
 * 앱에서 DB 내용, 파일, 런타임 설정을 암호화하고 복호화합니다.
 * 새 데이터는 용도별 키를 쓰는 LRG2로 저장하고, 예전 LRG1 데이터도 읽습니다.
 * LRG2 본문은 Base64(12바이트 nonce + 암호문 + 16바이트 인증 태그)이며, 형식 접두사는 DB와 파일에서 구분에 사용합니다.
 * AES-GCM은 내용을 숨기는 동시에 변조도 감지하므로 인증 검사에 실패한 데이터는 평문처럼 사용하지 않습니다.
 */
public final class DataCipher {
    /** 새로 저장하는 암호문의 형식 표시자입니다. */
    public static final String PREFIX = "LRG2:";
    /** 기존 데이터 복호화에만 쓰는 이전 형식 표시자입니다. */
    public static final String LEGACY_PREFIX = "LRG1:";
    /** LRG1 암호문을 예전 방식 그대로 확인하기 위한 인증 데이터입니다. */
    private static final byte[] LEGACY_AAD = "legal-reading/aes-gcm/v1".getBytes(StandardCharsets.US_ASCII);
    /** 이 접두사와 데이터 용도를 붙여 서로 다른 키와 인증 데이터를 만듭니다. */
    private static final String V2_DOMAIN = "legal-reading/aes-gcm/v2/";
    private static final SecureRandom RANDOM = new SecureRandom();
    private DataCipher() {}

    /** 설정된 경로가 없으면 사용자 홈 아래의 기본 키 파일 경로를 돌려줍니다. */
    public static Path keyPath() {
        String configured = System.getProperty("legal.crypto.key-file", System.getenv("LEGAL_CRYPTO_KEY_FILE"));
        return configured == null || configured.isBlank()
            ? Path.of(System.getProperty("user.home"), ".legal-reading", "security", "data-key.bin")
            : Path.of(configured);
    }

    /** 저장된 마스터 키를 읽습니다. 키가 없거나 크기가 다르면 새 키를 만들지 않고 중단합니다. */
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

    /** 마스터 키에서 용도별 AES 키를 만듭니다. 예를 들어 DB와 파일은 서로 다른 키를 받습니다. */
    private static SecretKeySpec derivedKey(String purpose) {
        byte[] master = masterKey();
        byte[] derived = null;
        try {
            // HMAC 기반 키 분리: 같은 마스터 키를 쓰더라도 목적 이름이 다르면 결과 키가 달라집니다.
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

    /** 앱 시작 시 키 파일을 미리 확인해 설정 오류를 일찍 발견합니다. */
    public static void verifyKey() {
        byte[] bytes = masterKey();
        Arrays.fill(bytes, (byte) 0);
    }

    /** 자동 로그인 서명용 키입니다. 기존 로그인 쿠키와 호환되도록 파생 규칙을 유지합니다. */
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

    /** 답변 평가표 토큰 서명에만 쓰는 별도 키입니다. */
    public static String answerFeedbackKey() {
        byte[] master = masterKey();
        byte[] bytes = null;
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(master, "HmacSHA256"));
            bytes = mac.doFinal("legal-reading/answer-feedback-token/v1".getBytes(StandardCharsets.US_ASCII));
            return Base64.getEncoder().encodeToString(bytes);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Feedback token key derivation failed", e);
        } finally {
            Arrays.fill(master, (byte) 0);
            if (bytes != null) Arrays.fill(bytes, (byte) 0);
        }
    }

    /** 내부 바이트 처리용 호환 메서드입니다. 새 기능은 파일·설정처럼 용도를 지정하는 메서드를 사용합니다. */
    public static byte[] encrypt(byte[] plain) {
        return encryptV2("raw", plain);
    }

    /** 내부 바이트 복호화용 호환 메서드입니다. 새 기능은 파일·설정처럼 용도를 지정하는 메서드를 사용합니다. */
    public static byte[] decrypt(byte[] envelope) {
        return decryptV2("raw", envelope);
    }

    /** DB에 저장할 문자열을 UTF-8로 바꾼 뒤 LRG2 암호문으로 감쌉니다. */
    public static String encryptText(String value) {
        return value == null ? null : PREFIX + Base64.getEncoder().encodeToString(
            encryptV2("database-text", value.getBytes(StandardCharsets.UTF_8)));
    }

    /** LRG2·LRG1 문자열은 복호화하고, 암호화되지 않은 DB 값은 오류로 처리합니다. */
    public static String decryptText(String value) {
        if (value == null) return null;
        if (value.startsWith(PREFIX)) {
            // LRG2 DB 값은 'database-text' 용도로만 만든 키로 확인합니다.
            return new String(decryptV2("database-text", decodeEnvelope(value)), StandardCharsets.UTF_8);
        }
        if (value.startsWith(LEGACY_PREFIX)) {
            // 기존 DB 값을 계속 읽을 수 있도록 이전 키·인증 규칙을 지원합니다.
            byte[] encoded = Base64.getDecoder().decode(value.substring(LEGACY_PREFIX.length()));
            return new String(decryptLegacy(encoded), StandardCharsets.UTF_8);
        }
        throw new IllegalStateException("Unencrypted data detected: run the offline migration before starting the server");
    }

    /** 마이그레이션 도구가 LRG1·LRG2 데이터를 이미 암호화된 값으로 구분할 때 씁니다. */
    public static boolean isEncryptedText(String value) {
        return value != null && (value.startsWith(PREFIX) || value.startsWith(LEGACY_PREFIX));
    }

    /** 일반 첨부 파일을 파일 전용 키로 암호화합니다. DB 문자열 암호문과 서로 바꿔 쓸 수 없습니다. */
    public static byte[] encryptFile(byte[] value) {
        return envelope("file", value);
    }

    /** 일반 첨부 파일을 복호화하며, 이전 LRG1 파일도 읽습니다. */
    public static byte[] decryptFile(byte[] value) {
        return decryptFileEnvelope(value, "file");
    }

    /** DB 비밀번호와 AI 토큰이 들어 있는 설정 파일을 전용 키로 암호화합니다. 일반 첨부 파일과도 키를 분리합니다. */
    public static byte[] encryptRuntimeFile(byte[] value) {
        return envelope("runtime-config", value);
    }

    /** 설정 파일을 읽습니다. 이전 설정 파일도 호환을 위해 복호화할 수 있습니다. */
    public static byte[] decryptRuntimeFile(byte[] value) {
        return decryptFileEnvelope(value, "runtime-config");
    }

    /** 암호문 앞에 형식 표시자를 붙여 파일로 저장할 수 있는 바이트 배열을 만듭니다. */
    private static byte[] envelope(String purpose, byte[] value) {
        // 파일은 텍스트 접두사를 먼저 기록하고, 뒤에 Base64로 표현한 바이너리 암호문을 저장합니다.
        String encoded = PREFIX + Base64.getEncoder().encodeToString(encryptV2(purpose, value));
        return encoded.getBytes(StandardCharsets.US_ASCII);
    }

    /** LRG2는 요청한 용도로 복호화하고, LRG1은 과거 파일 형식대로 처리합니다. */
    private static byte[] decryptFileEnvelope(byte[] value, String purpose) {
        String text = new String(value, StandardCharsets.US_ASCII);
        // 현재 형식은 호출자가 지정한 용도 키로 확인합니다. 다른 종류의 파일을 잘못 열면 GCM 인증에서 실패합니다.
        if (text.startsWith(PREFIX)) return decryptV2(purpose, decodeEnvelope(text));
        if (text.startsWith(LEGACY_PREFIX)) {
            // 과거 파일은 Base64 본문을 한 겹 더 감싸 저장했으므로 예전 구조를 그대로 풀어야 합니다.
            byte[] oldPayload = decryptLegacy(decodeEnvelope(text));
            return Base64.getDecoder().decode(new String(oldPayload, StandardCharsets.US_ASCII));
        }
        throw new IllegalStateException("Unencrypted or unsupported encrypted file");
    }

    /** 형식 표시자를 제거하고 Base64 본문을 암호문 바이트로 바꿉니다. */
    private static byte[] decodeEnvelope(String value) {
        int prefixLength = value.startsWith(PREFIX) ? PREFIX.length() : LEGACY_PREFIX.length();
        return Base64.getDecoder().decode(value.substring(prefixLength));
    }

    /** 목적별 키와 AES-GCM을 사용해 nonce + 암호문 + 인증 태그를 만듭니다. */
    private static byte[] encryptV2(String purpose, byte[] plain) {
        try {
            // GCM nonce(한 번만 쓰는 임의 값)는 암호문 앞에 저장해 복호화 때 다시 사용합니다.
            byte[] nonce = new byte[12];
            RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, derivedKey(purpose), new GCMParameterSpec(128, nonce));
            // 목적도 인증하므로 다른 용도의 암호문으로 바꿔 끼우면 검증에서 실패합니다.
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

    /** 저장된 nonce와 목적별 키를 이용해 무결성을 확인한 뒤 평문을 돌려줍니다. */
    private static byte[] decryptV2(String purpose, byte[] envelope) {
        // nonce 12바이트와 GCM 인증 태그 16바이트보다 짧으면 유효한 암호문이 아닙니다.
        if (envelope.length < 28) throw new IllegalArgumentException("Invalid encrypted envelope");
        try {
            // 암호화 때 앞에 붙인 nonce를 떼어내고, 남은 암호문과 인증 태그를 함께 검증합니다.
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

    /** LRG1은 마스터 키와 예전 인증 문구를 그대로 사용해야 기존 값을 읽을 수 있습니다. */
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
