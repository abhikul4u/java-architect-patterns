# java-architect-patterns

[![build](https://github.com/abhikul4u/java-architect-patterns/actions/workflows/build.yml/badge.svg)](https://github.com/abhikul4u/java-architect-patterns/actions/workflows/build.yml)

Companion code for **The Java Architect's Design Pattern Book**, a 27-part series on
[Architect's Notebook](https://architect-abhikul.blogspot.com) by Abhijit Kulkarni.

The posts keep code short and to the point. This repository holds the full version:
commented production-style code, tests that prove each claim, and JMH benchmarks for
every performance statement.

## How it is organized

| Folder | Post | Patterns |
|---|---|---|
| `01-sharing-one-thing-safely` | 1. Singleton vs Multiton: The Office Canteen | Singleton, Multiton, Object Pool, Flyweight, dependency injection scopes |
| `benchmarks` | all posts | JMH benchmarks, grouped by post |

More folders are added as posts are published.

The running example is a fictional Indian payments and commerce platform: payment IDs,
acquiring banks, merchant fees in paise, checkout and receipts. It is invented for
teaching and does not describe any real company's system.

## Build and run

Requires Java 21 or newer (CI builds on Java 21 and Java 25) and Maven 3.9+.

```bash
mvn verify                                   # compile, run all tests, package benchmarks
java -jar benchmarks/target/benchmarks.jar   # full JMH run (takes a while)
java -jar benchmarks/target/benchmarks.jar -f 1 -wi 2 -i 3 sharing   # quick look at post 1
```

Benchmark numbers depend on hardware and JVM. Treat them as relative comparisons, and
run them on your own machine before drawing conclusions.

## License

Apache License 2.0. See [LICENSE](LICENSE).
