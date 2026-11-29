package com.example.project.legal;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class LocalAiBridgeAuthTest {
    private static final String TOKEN = "test-only-bridge-token-that-is-long-enough";
    private static final String MODEL = "test-model";

    @Test
    void acceptsTheExpectedModelWhenItsHealthProofMatchesTheToken() throws Exception {
        var server = proofServer();
        try {
            server.start();
            assertThat(LocalAiBridgeAuth.verify(TOKEN, MODEL, server.getAddress().getPort())).isTrue();
        } finally { server.stop(0); }
    }

    @Test
    void rejectsAListenerThatCannotProveItKnowsTheToken() throws Exception {
        var server = proofServer();
        try {
            server.start();
            assertThat(LocalAiBridgeAuth.verify(TOKEN + "wrong", MODEL, server.getAddress().getPort())).isFalse();
        } finally { server.stop(0); }
    }

    @Test
    void rejectsAValidProofForUnexpectedModel() throws Exception {
        var server = proofServer();
        try {
            server.start();
            assertThat(LocalAiBridgeAuth.verify(TOKEN, "different-model", server.getAddress().getPort())).isFalse();
        } finally { server.stop(0); }
    }

    private HttpServer proofServer() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/health", exchange -> {
            String nonce = exchange.getRequestHeaders().getFirst("X-Local-AI-Challenge");
            String proof = proof(TOKEN, nonce, MODEL);
            byte[] body = ("{\"ready\":true,\"model\":\"" + MODEL + "\",\"proof\":\"" + proof + "\"}")
                .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        return server;
    }

    private String proof(String token, String nonce, String model) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(token.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] message = ("legal-reading/local-ai-health/v1:" + nonce + ":" + model).getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(mac.doFinal(message));
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }
}
