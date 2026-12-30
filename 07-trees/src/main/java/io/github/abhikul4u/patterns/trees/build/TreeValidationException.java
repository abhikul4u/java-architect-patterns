package io.github.abhikul4u.patterns.trees.build;

import java.util.List;

/** Every problem found in one pass, so the person fixing the data sees all of them at once. */
public final class TreeValidationException extends RuntimeException {

    private final List<String> problems;

    public TreeValidationException(List<String> problems) {
        super(problems.size() + " problem(s) in the merchant hierarchy: " + problems);
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
