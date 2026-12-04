package io.unitmesh.sdk;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Typed Java 21 client for the UnitMesh Global Virtual Banking & Open Payment Infrastructure.
 * Serializes all monetary amounts as plain decimal strings (never floating-point numbers).
 */
public class UnitMeshClient {

    private final String baseUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private volatile String accessToken;
    private volatile Instant projectJwtExpiresAt = Instant.EPOCH;

    public UnitMeshClient(String baseUrl, String accessToken, String apiKey) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.accessToken = accessToken;
        this.apiKey = apiKey;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    public static UnitMeshClient withApiKey(String baseUrl, String apiKey) {
        return new UnitMeshClient(baseUrl, null, apiKey);
    }

    public static UnitMeshClient withBearerToken(String baseUrl, String accessToken) {
        return new UnitMeshClient(baseUrl, accessToken, null);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Account(
            String id,
            String accountNumber,
            String ownerUserId,
            String projectId,
            String currencyCode,
            String accountType,
            String accountName,
            String status,
            String availableBalance,
            String createdAt
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record LedgerTransaction(
            String id,
            String reference,
            String transactionType,
            String status,
            String amount,
            String currencyCode,
            String description,
            String createdAt,
            String postedAt
    ) {}

    public Account createAccount(String currencyCode, String accountName) {
        Map<String, Object> body = Map.of("currencyCode", currencyCode, "accountName", accountName);
        return execute("POST", "/api/v1/accounts", body, null, new TypeReference<>() {}, false);
    }

    public List<Account> listAccounts() {
        return execute("GET", "/api/v1/accounts", null, null, new TypeReference<>() {}, false);
    }

    public LedgerTransaction mint(String accountId, BigDecimal amount, String description, String idempotencyKey) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("accountId", accountId);
        body.put("amount", amount.toPlainString());
        if (description != null) body.put("description", description);
        return execute("POST", "/api/v1/mint", body, idempotencyKey != null ? idempotencyKey : UUID.randomUUID().toString(),
                new TypeReference<>() {}, false);
    }

    public LedgerTransaction transfer(
            String fromAccountId,
            String toAccountNumber,
            BigDecimal amount,
            String currency,
            String description,
            String idempotencyKey
    ) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fromAccountId", fromAccountId);
        body.put("toAccountNumber", toAccountNumber);
        body.put("amount", amount.toPlainString());
        body.put("currency", currency);
        if (description != null) body.put("description", description);
        return execute("POST", "/api/v1/transfers", body, idempotencyKey != null ? idempotencyKey : UUID.randomUUID().toString(),
                new TypeReference<>() {}, false);
    }

    public List<LedgerTransaction> listTransactions(int page, int size) {
        return execute("GET", "/api/v1/transactions?page=" + page + "&size=" + size,
                null, null, new TypeReference<>() {}, false);
    }

    private synchronized String resolveBearerToken() {
        if (apiKey != null && (accessToken == null || Instant.now().isAfter(projectJwtExpiresAt.minusSeconds(15)))) {
            JsonNode data = execute("POST", "/api/v1/auth/api-key/token", null, null, new TypeReference<>() {}, true);
            this.accessToken = data.get("accessToken").asText();
            long expiresIn = data.has("expiresIn") ? data.get("expiresIn").asLong(300) : 300;
            this.projectJwtExpiresAt = Instant.now().plusSeconds(expiresIn);
        }
        return accessToken;
    }

    private <T> T execute(
            String method,
            String path,
            Object body,
            String idempotencyKey,
            TypeReference<T> dataType,
            boolean isApiKeyExchange
    ) {
        try {
            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .timeout(Duration.ofSeconds(30))
                    .header("Accept", "application/json")
                    .header("X-Request-Id", UUID.randomUUID().toString());

            if (idempotencyKey != null) {
                reqBuilder.header("Idempotency-Key", idempotencyKey);
            }
            if (isApiKeyExchange) {
                reqBuilder.header("X-API-Key", apiKey);
            } else {
                String token = resolveBearerToken();
                if (token != null) {
                    reqBuilder.header("Authorization", "Bearer " + token);
                }
            }

            if (body != null) {
                reqBuilder.header("Content-Type", "application/json");
                reqBuilder.method(method, HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)));
            } else {
                reqBuilder.method(method, HttpRequest.BodyPublishers.noBody());
            }

            HttpResponse<String> response = httpClient.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString());
            JsonNode root = objectMapper.readTree(response.body());
            boolean success = root.path("success").asBoolean(false);
            if (response.statusCode() >= 400 || !success) {
                JsonNode err = root.path("error");
                String code = err.path("code").asText("INTERNAL_ERROR");
                String message = err.path("message").asText("Request failed");
                String requestId = root.path("meta").path("requestId").asText(null);
                Map<String, Object> details = err.has("details") && !err.get("details").isNull()
                        ? objectMapper.convertValue(err.get("details"), new TypeReference<>() {})
                        : null;
                throw new UnitMeshException(response.statusCode(), code, message, requestId, details);
            }
            return objectMapper.convertValue(root.get("data"), dataType);
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new RuntimeException("UnitMesh SDK HTTP error: " + e.getMessage(), e);
        }
    }
}
