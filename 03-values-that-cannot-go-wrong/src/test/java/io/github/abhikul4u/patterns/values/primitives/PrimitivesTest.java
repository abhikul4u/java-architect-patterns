package io.github.abhikul4u.patterns.values.primitives;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PrimitivesTest {

    @Test
    void merchantIdIsValidByConstruction() {
        assertThat(new MerchantId("MH-12345678")).hasToString("MH-12345678");
        assertThatThrownBy(() -> new MerchantId("asha@example.com")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void upiIdIsNormalizedSoEqualIdsAreEqual() {
        UpiId a = new UpiId("  Asha.K@OKBANK ");
        assertThat(a).isEqualTo(new UpiId("asha.k@okbank"));
        assertThat(a.handle()).isEqualTo("okbank");
        assertThatThrownBy(() -> new UpiId("no-at-sign")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void upiIdIsMaskedInLogsButAvailableWhenNeeded() {
        UpiId id = new UpiId("asha.k@okbank");
        assertThat(id.toString()).isEqualTo("a*****@okbank").doesNotContain("asha");
        assertThat("payment failed for " + id).doesNotContain("asha.k");
        assertThat(id.value()).isEqualTo("asha.k@okbank");
    }

    @Test
    void gstinFormatAndStateCode() {
        Gstin gstin = new Gstin("27AAAAA0000A1Z5");
        assertThat(gstin.stateCode()).isEqualTo("27");
        assertThatThrownBy(() -> new Gstin("27AAAAA0000A1X5")).isInstanceOf(IllegalArgumentException.class);
    }
}
