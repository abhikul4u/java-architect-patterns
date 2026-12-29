package io.github.abhikul4u.patterns.integrating.webhook;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * The HTTP edge for partner webhooks: check, store, answer fast. Nothing else.
 *
 * <p>Partners wait only a few seconds for our reply and retry on anything but a 2xx. If we did the
 * real work here (translate, update the database, notify the customer), one slow step makes the
 * partner retry and sends us duplicates. So the receiver verifies the signature, stores the raw
 * message in an inbox and returns 202. A separate {@link InboxProcessor} does the work.
 * In production the inbox is a table or a queue, written in the same request (see post 20).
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
    private final BlockingQueue<InboxItem> inbox = new LinkedBlockingQueue<>();

    public WebhookReceiver(Map<String, WebhookVerifier> verifierByPartner) {
        this.verifierByPartner = Map.copyOf(verifierByPartner);
    }

    /**
     * @param partner from the URL path, for example {@code /webhooks/courier-b}, never from the body
     */
    public Response receive(String partner, String signatureHeader, byte[] rawBody) {
        Objects.requireNonNull(rawBody, "rawBody");
        WebhookVerifier verifier = verifierByPartner.get(partner);
        if (verifier == null) {
            return new Response(404, "unknown partner");
        }
        if (rawBody.length > MAX_BODY_BYTES) {
            // Check size before computing an HMAC over it. Set the same limit at the gateway,
            // so an oversized body never reaches the application at all.
            return new Response(413, "too large");
        }
        WebhookVerifier.Result result = verifier.verify(signatureHeader, rawBody);
        if (result != WebhookVerifier.Result.VALID) {
            // 401 tells an honest partner their signing is broken; we log it and alert, no details in the reply.
            return new Response(401, "rejected");
        }
        inbox.add(new InboxItem(partner, new String(rawBody, StandardCharsets.UTF_8)));
        return new Response(202, "accepted");
    }

    public BlockingQueue<InboxItem> inbox() {
        return inbox;
    }
}
