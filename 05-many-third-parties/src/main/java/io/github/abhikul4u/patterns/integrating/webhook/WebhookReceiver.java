package io.github.abhikul4u.patterns.integrating.webhook;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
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
 */
public final class WebhookReceiver {

    /** A verified message waiting to be processed, kept exactly as received. */
    public record InboxItem(String partner, String rawBody) {
    }

    public record Response(int status, String reason) {
    }

    /** Courier updates are a few hundred bytes. Anything far bigger is a mistake or an attack. */
    public static final int MAX_BODY_BYTES = 256 * 1024;

    private final Map<String, WebhookVerifier> verifierByPartner;
    private final Map<String, TokenBucket> quotaByPartner = new HashMap<>();
    private final BlockingQueue<InboxItem> inbox = new LinkedBlockingQueue<>();

    /** Default quota: 200 requests a second per partner, bursts of up to 400. */
    public WebhookReceiver(Map<String, WebhookVerifier> verifierByPartner) {
        this(verifierByPartner, 200, 400, Clock.systemUTC());
    }

    public WebhookReceiver(Map<String, WebhookVerifier> verifierByPartner, double perSecond, double burst, Clock clock) {
        this.verifierByPartner = Map.copyOf(verifierByPartner);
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
            return new Response(404, "unknown partner");
        }
        if (rawBody.length > MAX_BODY_BYTES) {
            // Set the same limit at the gateway, so an oversized body never reaches us at all.
            return new Response(413, "too large");
        }
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/json")) {
            return new Response(415, "unsupported media type");
        }
        if (verifier.verify(signatureHeader, rawBody) != WebhookVerifier.Result.VALID) {
            // 401 tells an honest partner their signing is broken; we log it and alert, no details in the reply.
            return new Response(401, "rejected");
        }
        if (!quotaByPartner.get(partner).tryAcquire()) {
            return new Response(429, "slow down");       // the partner retries later; we stay healthy
        }
        inbox.add(new InboxItem(partner, new String(rawBody, StandardCharsets.UTF_8)));
        return new Response(202, "accepted");
    }

    public BlockingQueue<InboxItem> inbox() {
        return inbox;
    }
}
