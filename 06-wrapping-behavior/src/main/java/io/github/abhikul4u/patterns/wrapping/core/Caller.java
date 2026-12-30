package io.github.abhikul4u.patterns.wrapping.core;

import java.util.Objects;

/** Who is asking: a merchant reading its own statements, or one of our finance staff. */
public record Caller(String merchantId, boolean admin) {

    public Caller {
        Objects.requireNonNull(merchantId, "merchantId");
    }

    public static Caller merchant(String merchantId) {
        return new Caller(merchantId, false);
    }

    public static Caller financeAdmin() {
        return new Caller("finance", true);
    }

    public boolean mayRead(String statementMerchantId) {
        return admin || merchantId.equals(statementMerchantId);
    }
}
