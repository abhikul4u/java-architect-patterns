package io.github.abhikul4u.patterns.telling.pubsub;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdempotentHandlerTest {

    @Test
    void aRepeatIsSkipped() throws Exception {
        List<String> handled = new ArrayList<>();
        IdempotentHandler<String> handler = new IdempotentHandler<>(handled::add, s -> s, 100);

        handler.handle("evt_1");
        handler.handle("evt_1");
        handler.handle("evt_2");

        assertThat(handled).containsExactly("evt_1", "evt_2");
        assertThat(handler.skipped()).isEqualTo(1);
    }

    @Test
    void aFailedMessageIsNotRememberedSoItsRetryRuns() throws Exception {
        List<String> handled = new ArrayList<>();
        boolean[] fail = {true};
        IdempotentHandler<String> handler = new IdempotentHandler<>(s -> {
            if (fail[0]) {
                throw new IllegalStateException("database busy");
            }
            handled.add(s);
        }, s -> s, 100);

        assertThatThrownBy(() -> handler.handle("evt_1")).isInstanceOf(IllegalStateException.class);
        fail[0] = false;
        handler.handle("evt_1");

        assertThat(handled).containsExactly("evt_1");
        assertThat(handler.skipped()).isZero();
    }

    @Test
    void onlyTheMostRecentIdsAreKept() throws Exception {
        List<String> handled = new ArrayList<>();
        IdempotentHandler<String> handler = new IdempotentHandler<>(handled::add, s -> s, 2);

        handler.handle("a");
        handler.handle("b");
        handler.handle("c"); // "a" falls out of the window
        handler.handle("a");

        assertThat(handled).containsExactly("a", "b", "c", "a"); // why production keeps ids in a table
    }
}
