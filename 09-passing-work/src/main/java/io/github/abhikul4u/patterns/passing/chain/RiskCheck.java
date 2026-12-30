package io.github.abhikul4u.patterns.passing.chain;

import java.util.Optional;

/** One link in the risk chain: stop the payment, or pass it along by returning empty. */
public interface RiskCheck {

    /** A stable name, written to the audit trail. */
    String name();

    Optional<Decision.Stop> check(PaymentRequest payment);
}
