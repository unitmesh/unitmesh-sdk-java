# UnitMesh Java 21 SDK (`io.unitmesh:unitmesh-sdk`)

Official Java 21 SDK combining **OpenAPI Generator (`openapi-generator-maven-plugin`)** generated API clients & models for Identity, Payment, and Platform services with the ergonomic `UnitMeshClient` facade and constant-time HMAC-SHA256 `WebhookSignatureVerifier`.

> **Non-Cryptocurrency Notice:** UnitMesh is **NOT** a cryptocurrency, coin, or blockchain — it is open-source virtual accounting software. All balances represent closed-loop, non-redeemable virtual database units anchored on **UnitMesh HTS** with zero real-world monetary value.

- **Docs:** https://unitmesh.github.io/sdks/ · https://unitmesh.github.io/unitmesh-sdk-java/
- **Unified API Hub:** https://unitmesh.github.io/api/

## Usage

```java
UnitMeshClient client = UnitMeshClient.withApiKey(
    "http://localhost:8080",
    System.getenv("UNITMESH_API_KEY")
);

UnitMeshClient.Account account = client.createAccount("HTS", "Game Treasury");
UnitMeshClient.LedgerTransaction tx = client.transfer(
    account.id(),
    "UM1234567890",
    new BigDecimal("250.00"),
    "HTS",
    "Quest reward in UnitMesh HTS",
    UUID.randomUUID().toString()
);
```

## OpenAPI Code Generation

During `mvn compile` / `mvn test`, `openapi-generator-maven-plugin` automatically generates typed Java 21 native `HttpClient` clients from the bundled specs under `src/main/resources/openapi/`:
- `io.unitmesh.sdk.generated.identity.*`
- `io.unitmesh.sdk.generated.payment.*`
- `io.unitmesh.sdk.generated.platform.*`

```bash
mvn clean test
```
