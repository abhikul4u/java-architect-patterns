package io.github.abhikul4u.patterns.integrating.webhook;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

/**
 * Checks that a webhook really came from the partner and is fresh.
 *
 * <p>The scheme is the common one: the partner sends a header like {@code t=1798532100,v1=<hex>},
 * where the signature is HMAC-SHA256 over {@code t + "." + rawBody} with a secret we share.
 * Four details decide whether it is actually safe:
 * <ol>
 *   <li>Sign the raw bytes as received. Parse first and re-serialize, and whitespace or key order
 *       changes the bytes, so honest messages fail.</li>
 *   <li>Compare in constant time ({@link MessageDigest#isEqual}), so timing doesn't leak how much
 *       of a forged signature was right.</li>
 *   <li>Reject old timestamps, so a captured message can't be replayed next week.</li>
 *   <li>Accept the previous secret for a while, so a secret can be rotated without downtime.</li>
 * </ol>
 */
public final class WebhookVerifier {

    public enum Result { VALID, MALFORMED, TOO_OLD, BAD_SIGNATURE }

    private static final HexFormat HEX = HexFormat.of();
    /** Year 9999. Any later timestamp is nonsense, and larger values overflow {@link Instant}. */
    private static final long MAX_EPOCH_SECOND = 253_402_300_799L;
    /** A real header has a timestamp and one or two signatures. Refuse to do unbounded work. */
    private static final int MAX_SIGNATURES = 4;

    /** One initialized Mac per secret, never used directly: each check works on a clone. */
    private final List<Mac> prototypes = new ArrayList<>();
    private final Duration tolerance;
    private final Clock clock;

    /**
     * @param secrets the current secret first, then any previous one still accepted during rotation
     */
    public WebhookVerifier(List<String> secrets, Duration tolerance, Clock clock) {
        if (secrets.isEmpty()) {
            throw new IllegalArgumentException("at least one secret");
        }
        for (String secret : secrets) {
            // Mac is not thread-safe, and getInstance plus init is the slow part. Cloning an
            // initialized Mac skips both. We avoid a ThreadLocal on purpose: with virtual threads
            // (Java 21) every request runs on a new thread, so a per-thread cache never gets reused.
            prototypes.add(newMac(secret.getBytes(StandardCharsets.UTF_8)));
        }
        this.tolerance = tolerance;
        this.clock = clock;
    }

    public Result verify(String signatureHeader, byte[] rawBody) {
        long timestamp = -1;
        List<byte[]> candidates = new ArrayList<>();
        if (signatureHeader == null) {
            return Result.MALFORMED;
        }
        for (String part : signatureHeader.split(",")) {
            String[] kv = part.strip().split("=", 2);
            if (kv.length != 2) {
                return Result.MALFORMED;
            }
            try {
                switch (kv[0]) {
                    case "t" -> timestamp = Long.parseLong(kv[1]);
                    case "v1" -> {                                        // a partner may send one per secret
                        if (candidates.size() == MAX_SIGNATURES) {
                            return Result.MALFORMED;
                        }
                        candidates.add(HEX.parseHex(kv[1]));
                    }
                    default -> { /* unknown scheme versions are ignored, not fatal */ }
                }
            } catch (IllegalArgumentException e) {   // covers NumberFormatException and bad hex
                return Result.MALFORMED;
            }
        }
        if (timestamp < 0 || candidates.isEmpty()) {
            return Result.MALFORMED;
        }
        if (timestamp > MAX_EPOCH_SECOND) {
            return Result.MALFORMED;          // Instant.ofEpochSecond would throw: a crafted header must not cause a 500
        }
        Duration age = Duration.between(Instant.ofEpochSecond(timestamp), clock.instant()).abs();
        if (age.compareTo(tolerance) > 0) {
            return Result.TOO_OLD;
        }
        byte[] signed = signedPayload(timestamp, rawBody);
        for (Mac prototype : prototypes) {
            byte[] expected = copyOf(prototype).doFinal(signed);
            for (byte[] candidate : candidates) {
                if (MessageDigest.isEqual(expected, candidate)) {
                    return Result.VALID;
                }
            }
        }
        return Result.BAD_SIGNATURE;
    }

    /** What the partner does on their side. Also used by tests and by our own outbound webhooks. */
    public static String sign(String secret, long timestamp, byte[] rawBody) {
        Mac mac = newMac(secret.getBytes(StandardCharsets.UTF_8));
        return "t=" + timestamp + ",v1=" + HEX.formatHex(mac.doFinal(signedPayload(timestamp, rawBody)));
    }

    private static byte[] signedPayload(long timestamp, byte[] rawBody) {
        byte[] prefix = (timestamp + ".").getBytes(StandardCharsets.US_ASCII);
        byte[] out = new byte[prefix.length + rawBody.length];
        System.arraycopy(prefix, 0, out, 0, prefix.length);
        System.arraycopy(rawBody, 0, out, prefix.length, rawBody.length);
        return out;
    }

    private static Mac copyOf(Mac prototype) {
        try {
            return (Mac) prototype.clone();       // the JDK's HmacSHA256 supports clone
        } catch (CloneNotSupportedException e) {
            throw new IllegalStateException("this JCE provider can't clone a Mac; create one per call instead", e);
        }
    }

    private static Mac newMac(byte[] key) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return mac;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is required on every Java platform", e);
        }
    }
}
