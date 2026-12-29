package io.github.abhikul4u.patterns.connecting.notify;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Three channel implementations. Real ones would call an SMS gateway, an email service and a messaging API. */
public final class Channels {

    private Channels() { }

    abstract static class Recording implements Channel {
        private final List<String> sent = new CopyOnWriteArrayList<>();

        @Override
        public void deliver(String recipient, String text) {
            if (text.length() > maxLength()) {
                throw new IllegalArgumentException(name() + " message too long: " + text.length());
            }
            sent.add(recipient + " | " + text);
        }

        @Override
        public List<String> outbox() {
            return List.copyOf(sent);
        }
    }

    /** The GSM 03.38 basic character set; anything else forces the whole SMS into UCS-2. */
    private static final String GSM_BASIC =
            "@\u00a3$\u00a5\u00e8\u00e9\u00f9\u00ec\u00f2\u00c7\n\u00d8\u00f8\r\u00c5\u00e5\u0394_\u03a6\u0393\u039b\u03a9\u03a0\u03a8\u03a3\u0398\u039e"
            + "\u00c6\u00e6\u00df\u00c9 !\"#\u00a4%&'()*+,-./0123456789:;<=>?\u00a1ABCDEFGHIJKLMNOPQRSTUVWXYZ"
            + "\u00c4\u00d6\u00d1\u00dc\u00a7\u00bfabcdefghijklmnopqrstuvwxyz\u00e4\u00f6\u00f1\u00fc\u00e0";
    /** Extension characters: still GSM-7, but each takes two of the 160 slots. */
    private static final String GSM_EXTENSION = "^{}\\[~]|\u20ac\f";

    /**
     * How many of an SMS segment's slots a text uses, and in which encoding.
     * A single character outside GSM-7, such as the rupee sign or a curly quote, switches the whole
     * message to UCS-2, where one segment holds 70 characters instead of 160.
     */
    public static int smsCapacityFor(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (GSM_BASIC.indexOf(c) < 0 && GSM_EXTENSION.indexOf(c) < 0) {
                return 70;                                   // UCS-2
            }
        }
        return 160;                                          // GSM-7
    }

    static int gsmLength(String text) {
        int length = 0;
        for (int i = 0; i < text.length(); i++) {
            length += GSM_EXTENSION.indexOf(text.charAt(i)) >= 0 ? 2 : 1;
        }
        return length;
    }

    /**
     * SMS, with our policy of one segment per message, because every extra segment is billed.
     * The limit depends on the encoding the text forces. In India, business SMS must also match a
     * template registered on the operators' DLT platforms (TRAI's TCCCPR 2018), so each wording a
     * message can render needs its own registered template.
     */
    public static Channel sms() {
        return new Recording() {
            public String name() { return "sms"; }
            public int maxLength() { return 160; }

            @Override
            public void deliver(String recipient, String text) {
                int capacity = smsCapacityFor(text);
                int used = capacity == 160 ? gsmLength(text) : text.length();
                if (used > capacity) {
                    throw new IllegalArgumentException("sms needs more than one segment: " + used
                            + " of " + capacity + (capacity == 70 ? " (UCS-2: text has a non-GSM character)" : ""));
                }
                super.deliver(recipient, text);
            }
        };
    }

    public static Channel email() {
        return new Recording() {
            public String name() { return "email"; }
            public int maxLength() { return 100_000; }
        };
    }

    /** Our own template limit for chat messages, kept short on purpose. */
    public static Channel whatsApp() {
        return new Recording() {
            public String name() { return "whatsapp"; }
            public int maxLength() { return 1_000; }
        };
    }
}
