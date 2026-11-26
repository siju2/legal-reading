package com.example.project.legal;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * 서버 포트에 연결하기 전에 실제 로컬 AI 브리지인지 확인합니다.
 * 임의의 로컬 프로그램에 인증 토큰을 보내지 않도록, 토큰 대신 매번 다른 난수의 HMAC 증명을 확인합니다.
 */
final class LocalAiBridgeAuth {
    private static final String PROOF_DOMAIN = "legal-reading/local-ai-health/v1:";
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .proxy(HttpClient.Builder.NO_PROXY)
        .connectTimeout(Duration.ofSeconds(1))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build();

    private LocalAiBridgeAuth() {}

    static boolean verify(String token, String expectedModel, int port) {
        if (token == null || token.isBlank() || expectedModel == null || expectedModel.isBlank()) return false;
        byte[] nonceBytes = new byte[32];
        RANDOM.nextBytes(nonceBytes);
        String nonce = HexFormat.of().formatHex(nonceBytes);
        try {
            var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/health"))
                .timeout(Duration.ofSeconds(2))
                .header("X-Local-AI-Challenge", nonce)
                .GET().build();
            var response = CLIENT.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() != 200 && response.statusCode() != 503) return false;
            byte[] body;
            try (InputStream stream = response.body()) {
                body = stream.readNBytes(4097);
            }
            if (body.length > 4096) return false;
            var health = JSON.readTree(body);
            String actualModel = health.path("model").asText("");
            String proof = health.path("proof").asText("");
            if (!expectedModel.equals(actualModel) || proof.length() != 64) return false;
            byte[] expected = proof(token, nonce, actualModel).getBytes(StandardCharsets.US_ASCII);
            return MessageDigest.isEqual(expected, proof.getBytes(StandardCharsets.US_ASCII));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } catch (Exception unavailableOrUntrusted) {
            return false;
        }
    }

    private static String proof(String token, String nonce, String model) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        byte[] key = token.getBytes(StandardCharsets.UTF_8);
        try {
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] message = (PROOF_DOMAIN + nonce + ":" + model).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(mac.doFinal(message));
        } finally {
            java.util.Arrays.fill(key, (byte) 0);
        }
    }
}
