package io.github.abhikul4u.patterns.integrating.contract;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Consumer-driven contract: what we, the consumer, actually rely on in a partner's message.
 *
 * <p>Not their whole schema: only the fields we read and the status values we map. We share it
 * with the partner (or run it against the samples they publish), so a change that would break us
 * shows up in a test before it shows up in production. Anything outside the contract they may
 * change freely, which is what keeps contracts from freezing a partner's API.
 *
 * @param partner        which partner this contract is for
 * @param requiredFields fields our translator reads and can't do without
 * @param statusField    the field holding the status
 * @param knownStatuses  values our translator maps; anything else would become UNKNOWN
 */
public record ConsumerContract(String partner, Set<String> requiredFields, String statusField, Set<String> knownStatuses) {

    public ConsumerContract {
        requiredFields = Set.copyOf(requiredFields);
        knownStatuses = Set.copyOf(knownStatuses);
    }

    /** Returns what breaks the contract; an empty list means the message is fine for us. */
    public List<String> violations(Map<String, ?> message) {
        List<String> problems = new ArrayList<>();
        for (String field : requiredFields) {
            Object v = message.get(field);
            if (v == null || v.toString().isBlank()) {
                problems.add("missing " + field);
            }
        }
        Object status = message.get(statusField);
        if (status != null && !knownStatuses.contains(status.toString())) {
            problems.add("unknown " + statusField + " '" + status + "'");
        }
        return problems;
    }
}
