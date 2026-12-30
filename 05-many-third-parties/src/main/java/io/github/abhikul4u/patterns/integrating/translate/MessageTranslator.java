package io.github.abhikul4u.patterns.integrating.translate;

import io.github.abhikul4u.patterns.integrating.canonical.ShipmentEvent;

import java.util.Map;

/**
 * Message Translator: turns one partner's message into our {@link ShipmentEvent}.
 *
 * <p>One translator per partner (and per partner version, if they differ a lot). With N partners
 * and one canonical model we write N translators, not N x M point-to-point mappings.
 */
public interface MessageTranslator {

    /** The partner this translator understands, for example {@code "courier-a"}. */
    String partner();

    /**
     * Which version of this partner's mapping is in use. Recorded with every event it produces, so
     * when a mapping bug is found we can list exactly which events it touched. Change it whenever
     * the mapping changes.
     */
    String mappingVersion();

    /**
     * @param fixes records which corrections were applied, for the audit trail
     * @throws TranslationException if the message is missing something we can't do without;
     *         the caller parks it for a person to look at, it is never silently dropped
     */
    ShipmentEvent translate(Map<String, String> message, CorrectionLog fixes);

    /** Translates without keeping a record of corrections; for tests and one-off use. */
    default ShipmentEvent translate(Map<String, String> message) {
        return translate(message, new CorrectionLog());
    }

    /** Reads a field we can't work without. Tolerant of everything else. */
    static String required(Map<String, String> message, String field, String partner) {
        String value = message.get(field);
        if (value == null || value.isBlank()) {
            throw new TranslationException(partner + ": missing required field '" + field + "'");
        }
        return value.strip();
    }
}
