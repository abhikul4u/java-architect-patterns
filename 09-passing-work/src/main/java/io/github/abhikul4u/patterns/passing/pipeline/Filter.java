package io.github.abhikul4u.patterns.passing.pipeline;

/** One stage of a pipeline. It knows nothing about the stages before or after it. */
public interface Filter<I, O> {

    /** A stable name, written next to every item the filter drops. */
    String name();

    Result<O> apply(I input);
}
