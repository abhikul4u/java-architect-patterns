package io.github.abhikul4u.patterns.integrating.webhook;

import io.github.abhikul4u.patterns.integrating.audit.AuditEntry;
import io.github.abhikul4u.patterns.integrating.audit.AuditTrail;
import io.github.abhikul4u.patterns.integrating.audit.InMemoryAuditTrail;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * The HTTP edge for partner webhooks: a security gate, then store, then answer fast. Nothing else.
 *
 * <p>Every request passes the same checks, cheapest first, and the first failure answers:
 * <ol>
 *   <li>Known partner, from the URL path (404). Never from the body.</li>
 *   <li>Body size (413), before we spend CPU hashing it.</li>
 *   <li>Content type (415): partners send JSON; anything else is a mistake or a probe.</li>
 *   <li>Signature and freshness (401).</li>
 *   <li>The partner's quota (429), only after authentication. A quota checked before the signature
 *       lets anyone exhaust a real partner's allowance with forged requests. Limits per source IP,
 *       before authentication, belong at the gateway or WAF, along with TLS and any IP allow-list.</li>
 * </ol>
 * Partners wait only a few seconds and retry on anything but a 2xx, so the receiver stores the raw
 * message in an inbox and returns 202. {@link InboxProcessor} does the work. In production the inbox
 * is a table or a queue, written in the same request (see post 20).
 *
 * <p>Every request leaves an audit entry: RECEIVED with the new inbox id and the body's SHA-256,
 * or REJECTED with the status code. Rejections are the security half of the trail: a burst of 401s
 * from one partner's endpoint is either a broken integration or an attack, and both need a person.
 * At very high rejection rates, aggregate them (count per partner per minute) rather than writing
 * one entry each, so an attacker can't flood the audit store.
 */
public final class WebhookReceiver {

    /**
     * A verified message waiting to be processed, kept exactly as received.
     *
     * @param id         our id for this delivery; every audit entry about it carries this id
     * @param receivedAt when we accepted it, by our clock
     * @param sha256     hash of the raw body, so the audit trail can prove which bytes it refers to
     */
    public record InboxItem(String id, java.time.Instant receivedAt, String partner, String rawBody, String sha256) {
    }

    public record Response(int status, String reason) {
    }

    /** Courier updates are a few hundred bytes. Anything far bigger is a mistake or an attack. */
    public static final int MAX_BODY_BYTES = 256 * 1024;

    private final Map<String, WebhookVerifier> verifierByPartner;
    private final Map<String, TokenBucket> quotaByPartner = new HashMap<>();
    private final BlockingQueue<InboxItem> inbox = new LinkedBlockingQueue<>();
    private final Clock clock;
    private final AuditTrail audit;

    /** Default quota: 200 requests a second per partner, bursts of up to 400. */
    public WebhookReceiver(Map<String, WebhookVerifier> verifierByPartner) {
        this(verifierByPartner, 200, 400, Clock.systemUTC());
    }

    public WebhookReceiver(Map<String, WebhookVerifier> verifierByPartner, double perSecond, double burst, Clock clock) {
        this(verifierByPartner, perSecond, burst, clock, new InMemoryAuditTrail());
    }

    public WebhookReceiver(Map<String, WebhookVerifier> verifierByPartner, double perSecond, double burst, Clock clock,
                           AuditTrail audit) {
        this.verifierByPartner = Map.copyOf(verifierByPartner);
        this.clock = clock;
        this.audit = audit;
        verifierByPartner.keySet().forEach(p -> quotaByPartner.put(p, new TokenBucket(perSecond, burst, clock)));
    }

    /**
     * @param partner     from the URL path, for example {@code /webhooks/courier-b}, never from the body
     * @param contentType the request's Content-Type header
     */
    public Response receive(String partner, String contentType, String signatureHeader, byte[] rawBody) {
        Objects.requireNonNull(rawBody, "rawBody");
        WebhookVerifier verifier = verifierByPartner.get(partner);
        if (verifier == null) {
            return reject(partner, 404, "unknown partner", "");
        }
        if (rawBody.length > MAX_BODY_BYTES) {
            // Set the same limit at the gateway, so an oversized body never reaches us at all.
            return reject(partner, 413, "too large", rawBody.length + " bytes");
        }
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/json")) {
            return reject(partner, 415, "unsupported media type", "");
        }
        if (verifier.verify(signatureHeader, rawBody) != WebhookVerifier.Result.VALID) {
            // 401 tells an honest partner their signing is broken; we log it and alert, no details in the reply.
            return reject(partner, 401, "rejected", "body sha256 " + sha256(rawBody));
        }
        if (!quotaByPartner.get(partner).tryAcquire()) {
            return reject(partner, 429, "slow down", "");  // the partner retries later; we stay healthy
        }
        String hash = sha256(rawBody);
        InboxItem item = new InboxItem(UUID.randomUUID().toString(), clock.instant(), partner,
                new String(rawBody, StandardCharsets.UTF_8), hash);
        inbox.add(item);
        audit.record(new AuditEntry(item.receivedAt(), item.id(), partner, AuditEntry.Stage.RECEIVED, "",
                "202 accepted, body sha256 " + hash, "", List.of()));
        return new Response(202, "accepted");
    }

    private Response reject(String partner, int status, String reason, String detail) {
        // No body, no headers: only what a person needs to investigate, and nothing an attacker can use to fill our logs with their data.
        audit.record(new AuditEntry(clock.instant(), "", partner, AuditEntry.Stage.REJECTED, "",
                status + " " + reason + (detail.isEmpty() ? "" : ", " + detail), "", List.of()));
        return new Response(status, reason);
    }

    private static String sha256(byte[] body) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required on every Java platform", e);
        }
    }

    public AuditTrail audit() {
        return audit;
    }

    public BlockingQueue<InboxItem> inbox() {
        return inbox;
    }
}
