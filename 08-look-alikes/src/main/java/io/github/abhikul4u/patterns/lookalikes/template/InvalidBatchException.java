package io.github.abhikul4u.patterns.lookalikes.template;

import java.util.List;

/** Everything wrong with a batch, found before a single byte of the file is written. */
public final class InvalidBatchException extends RuntimeException {

    private final List<String> problems;

    public InvalidBatchException(List<String> problems) {
        super(problems.size() + " problem(s) in the settlement batch: " + problems);
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
