package io.github.abhikul4u.patterns.creating.prototype;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ReceiptTemplateTest {

    private ReceiptTemplate merchantTemplate() {
        return new ReceiptTemplate("Sunrise Tea Stall, Pune", "27AAAAA0000A1Z5", List.of("Thank you for shopping"));
    }

    @Test
    void shallowCloneLeaksLinesBetweenReceipts() {
        ReceiptTemplate template = merchantTemplate();
        ReceiptTemplate receiptA = template.shallowClone().addLine("Order ORD-1: 2 x Masala Chai");
        ReceiptTemplate receiptB = template.shallowClone();
        // The bug: receipt B, and the template itself, now show customer A's order.
        assertThat(receiptB.lines()).contains("Order ORD-1: 2 x Masala Chai");
        assertThat(template.lines()).hasSize(2);
        assertThat(receiptA.lines()).isEqualTo(receiptB.lines());
    }

    @Test
    void copyKeepsEachReceiptIndependent() {
        ReceiptTemplate template = merchantTemplate();
        template.copy().addLine("Order ORD-1: 2 x Masala Chai");
        ReceiptTemplate receiptB = template.copy();
        assertThat(receiptB.lines()).containsExactly("Thank you for shopping");
        assertThat(template.lines()).hasSize(1);
    }
}
