package io.unitmesh.sdk;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class UnitMeshSdkTest {

    @Test
    void webhookSignatureVerifiesAndRejectsTampering() {
        String secret = "whsec_java_test";
        String ts = "1764830000";
        String eventId = "evt_java_001";
        String rawBody = "{\"eventType\":\"balance.minted\",\"amount\":\"1000.00\"}";

        String sig = WebhookSignatureVerifier.computeSignature(ts, eventId, rawBody, secret);
        assertTrue(sig.startsWith("v1="));
        assertTrue(WebhookSignatureVerifier.verify(rawBody, sig, ts, eventId, secret, 300, Instant.ofEpochSecond(1764830100)));
        assertFalse(WebhookSignatureVerifier.verify(rawBody + " ", sig, ts, eventId, secret, 300, Instant.ofEpochSecond(1764830100)));
        assertFalse(WebhookSignatureVerifier.verify(rawBody, sig, ts, eventId, secret, 300, Instant.ofEpochSecond(1764830900)));
    }

    @Test
    void clientExchangesApiKeyAndPostsIdempotentTransfer() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
        AtomicReference<String> capturedIdemKey = new AtomicReference<>();
        AtomicReference<String> capturedAuth = new AtomicReference<>();

        server.createContext("/api/v1/auth/api-key/token", exchange -> {
            String resp = "{\"success\":true,\"data\":{\"accessToken\":\"jwt-proj-123\",\"expiresIn\":300},\"meta\":{},\"error\":null}";
            byte[] bytes = resp.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) { os.write(bytes); }
        });

        server.createContext("/api/v1/transfers", exchange -> {
            capturedIdemKey.set(exchange.getRequestHeaders().getFirst("Idempotency-Key"));
            capturedAuth.set(exchange.getRequestHeaders().getFirst("Authorization"));
            String resp = "{\"success\":true,\"data\":{\"id\":\"tx-1\",\"reference\":\"TRF-001\",\"transactionType\":\"TRANSFER\",\"status\":\"POSTED\",\"amount\":\"250.00\",\"currencyCode\":\"USD\"},\"meta\":{},\"error\":null}";
            byte[] bytes = resp.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) { os.write(bytes); }
        });

        server.start();
        try {
            String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            UnitMeshClient client = UnitMeshClient.withApiKey(baseUrl, "um_live_key");
            UnitMeshClient.LedgerTransaction tx = client.transfer(
                    "acc-1", "UM1234567890", new BigDecimal("250.00"), "USD", "Test", "idem-java-1"
            );
            assertEquals("POSTED", tx.status());
            assertEquals("250.00", tx.amount());
            assertEquals("idem-java-1", capturedIdemKey.get());
            assertEquals("Bearer jwt-proj-123", capturedAuth.get());
        } finally {
            server.stop(0);
        }
    }
}
