package io.github.abhikul4u.patterns.integrating.translate;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Normalizer: one entry point that routes each message to the right translator, so everything
 * leaving it is canonical.
 *
 * <p>We route on the partner, which we know from the endpoint or credentials the message came
 * through, never from a field inside the message: a payload can claim to be from anyone.
 */
public final class Normalizer {

    private final Map<String, MessageTranslator> byPartner;

    public Normalizer(List<MessageTranslator> translators) {
        Map<String, MessageTranslator> m = new HashMap<>();
        for (MessageTranslator t : translators) {
            if (m.putIfAbsent(t.partner(), t) != null) {
                // Two translators for one partner is a wiring bug: fail at startup, not at 2 a.m.
                throw new IllegalStateException("two translators for " + t.partner());
            }
        }
        this.byPartner = Map.copyOf(m);
    }

    public ShipmentEvent normalize(String partner, Map<String, String> message) {
        return normalize(partner, message, new CorrectionLog());
    }

    /** Same, recording the corrections applied into {@code fixes} for the audit trail. */
    public ShipmentEvent normalize(String partner, Map<String, String> message, CorrectionLog fixes) {
        Objects.requireNonNull(message, "message");
        return translatorFor(partner).translate(message, fixes);
    }

    /** The mapping version that would translate this partner's messages now. */
    public String mappingVersion(String partner) {
        return translatorFor(partner).mappingVersion();
    }

    private MessageTranslator translatorFor(String partner) {
        MessageTranslator t = byPartner.get(partner);
        if (t == null) {
            throw new TranslationException("no translator for partner " + partner);
        }
        return t;
    }

    public boolean knows(String partner) {
        return byPartner.containsKey(partner);
    }
}
