package io.unitmesh.sdk;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

/**
 * Verifies UnitMesh webhook signatures computed as HMAC-SHA256 over "timestamp.eventId.rawBody".
 */
public final class WebhookSignatureVerifier {

    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final String VERSION_PREFIX = "v1=";

    private WebhookSignatureVerifier() {}

    public static String computeSignature(String timestamp, String eventId, String rawBody, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            String payload = timestamp + "." + eventId + "." + rawBody;
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return VERSION_PREFIX + HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 webhook signature", e);
        }
    }

    public static boolean verify(
            String rawBody,
            String signature,
            String timestamp,
            String eventId,
            String secret,
            long toleranceSeconds
    ) {
        return verify(rawBody, signature, timestamp, eventId, secret, toleranceSeconds, Instant.now());
    }

    public static boolean verify(
            String rawBody,
            String signature,
            String timestamp,
            String eventId,
            String secret,
            long toleranceSeconds,
            Instant now
    ) {
        if (rawBody == null || signature == null || timestamp == null || eventId == null || secret == null) {
            return false;
        }
        if (signature.isBlank() || timestamp.isBlank() || eventId.isBlank() || secret.isBlank()) {
            return false;
        }

        if (toleranceSeconds > 0) {
            long parsedEpochSeconds;
            try {
                if (timestamp.chars().allMatch(Character::isDigit)) {
                    parsedEpochSeconds = Long.parseLong(timestamp);
                } else {
                    parsedEpochSeconds = Instant.parse(timestamp).getEpochSecond();
                }
            } catch (RuntimeException ex) {
                return false;
            }
            if (Math.abs(now.getEpochSecond() - parsedEpochSeconds) > toleranceSeconds) {
                return false;
            }
        }

        String expected = computeSignature(timestamp, eventId, rawBody, secret);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.trim().getBytes(StandardCharsets.UTF_8)
        );
    }
}
