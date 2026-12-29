package io.github.abhikul4u.patterns.connecting.notify;

import java.util.List;

/**
 * Bridge, implementation side: how a message travels. Each channel knows its own limits.
 *
 * <p>Messages (what to say) and channels (how to deliver) vary independently. Three messages and
 * three channels need six classes, not nine combinations, and a new channel needs one class.
 */
public interface Channel {

    String name();

    /** The most text one message may carry on this channel, by our own templates' rules. */
    int maxLength();

    void deliver(String recipient, String text);

    /** What was delivered, for tests and the local outbox. */
    List<String> outbox();
}
