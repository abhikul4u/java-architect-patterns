package io.github.abhikul4u.patterns.telling.classic;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LapsedListenerTest {

    @Test
    void widgetsThatAreNeverClosedPileUpAndAreAllCalled() {
        LiveTotals totals = new LiveTotals();
        List<TotalsWidget> firstPage = new ArrayList<>();
        for (int view = 0; view < 10_000; view++) {
            TotalsWidget widget = new TotalsWidget(totals, "M" + (100_000 + view % 50)); // a page view, then gone
            if (view == 0) {
                firstPage.add(widget);
            }
        }

        totals.update("M100001", 52_000_00);

        assertThat(totals.listenerCount()).isEqualTo(10_000);  // every widget is still reachable
        assertThat(firstPage.get(0).updates()).isEqualTo(1);   // and still called, long after its page closed
    }

    @Test
    void widgetsClosedWithTryWithResourcesLeaveNothingBehind() {
        LiveTotals totals = new LiveTotals();
        for (int view = 0; view < 10_000; view++) {
            try (TotalsWidget widget = new TotalsWidget(totals, "M100001")) {
                totals.update("M100001", view);
                assertThat(widget.shownPaise()).isEqualTo(view);
            }
        }

        assertThat(totals.listenerCount()).isZero();
    }
}
