package io.github.abhikul4u.patterns.wrapping.decorate;

/** A year of statements for one merchant. Expensive to build: twelve monthly queries. */
public interface AnnualReport {

    long totalPaise();

    int payments();
}
