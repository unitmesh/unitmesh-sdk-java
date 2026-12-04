# UnitMesh Java 21 SDK (`io.unitmesh:unitmesh-sdk`)

Official Java 21 client and constant-time HMAC-SHA256 webhook verifier for the **UnitMesh** Global Virtual Banking & Open Payment Infrastructure.

## Usage

```java
UnitMeshClient client = UnitMeshClient.withApiKey(
    "http://localhost:8080",
    System.getenv("UNITMESH_API_KEY")
);

UnitMeshClient.Account account = client.createAccount("USD", "Game Treasury");
UnitMeshClient.LedgerTransaction tx = client.transfer(
    account.id(),
    "UM1234567890",
    new BigDecimal("250.00"),
    "USD",
    "Quest reward",
    UUID.randomUUID().toString()
);
```

## Webhook Verification

```java
boolean valid = WebhookSignatureVerifier.verify(
    rawBody,
    signatureHeader,
    timestampHeader,
    eventIdHeader,
    webhookSecret,
    300L
);
```

## Build & Test

```bash
mvn test
```
