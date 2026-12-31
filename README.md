# java-architect-patterns

[![build](https://github.com/abhikul4u/java-architect-patterns/actions/workflows/build.yml/badge.svg)](https://github.com/abhikul4u/java-architect-patterns/actions/workflows/build.yml)

Companion code for **The Java Architect's Design Pattern Book**, a 27-part series on
[Architect's Notebook](https://architect-abhikul.blogspot.com) (start with
[post 0](https://architect-abhikul.blogspot.com/2026/12/why-design-patterns-still-matter-in.html)) by Abhijit Kulkarni.

The posts keep code short and to the point. This repository holds the full version:
commented production-style code, tests that prove each claim, and JMH benchmarks for
every performance statement.

## How it is organized

| Folder | Post | Patterns |
|---|---|---|
| `01-sharing-one-thing-safely` | [1. Object Sharing Patterns in Java: Singleton, Multiton, Object Pool and Flyweight](https://architect-abhikul.blogspot.com/2026/12/singleton-vs-multiton-office-canteen.html) | Singleton, Multiton, Object Pool, Flyweight, dependency injection scopes |
| `02-creating-the-right-object` | [2. Creational Design Patterns in Java: Factory, Builder and Prototype](https://architect-abhikul.blogspot.com/2026/12/creational-design-patterns-in-java.html) | Factory, Abstract Factory, Builder, Prototype, fluent interfaces |
| `03-values-that-cannot-go-wrong` | [3. Value Objects in Java: Immutable Object, Money Pattern and Null Object](https://architect-abhikul.blogspot.com/2026/12/value-objects-in-java-immutable-object.html) | Immutable objects, Value Object, domain primitives, Money, Null Object, Optional |
| `04-connecting` | [4. Structural Patterns in Java: Adapter, Facade, Bridge and Hexagonal Architecture](https://architect-abhikul.blogspot.com/2026/12/structural-patterns-in-java-adapter.html) | Adapter, Facade, Bridge, Ports and Adapters, modular monolith, architecture tests |
| `05-many-third-parties` | [5. Integration Patterns in Java: Canonical Data Model, Message Translator, Normalizer and Webhooks](https://architect-abhikul.blogspot.com/2026/12/integration-patterns-in-java-canonical.html) | Canonical Data Model, Message Translator, Normalizer, anti-corruption layer, Tolerant Reader, consumer-driven contracts, schema versioning, webhooks |
| `06-wrapping-behavior` | [6. Wrapper Patterns in Java: Decorator, Proxy and Interceptor](https://architect-abhikul.blogspot.com/2026/12/wrapper-patterns-in-java-decorator.html) | Decorator, protection proxy, caching proxy, virtual proxy, JDK dynamic proxy, interceptor chain, method validation, Spring AOP self-invocation |
| `07-trees` | [7. Tree Patterns in Java: Composite, Iterator and Visitor with Sealed Types](https://architect-abhikul.blogspot.com/2026/12/tree-patterns-in-java-composite.html) | Composite with sealed types, Iterator without recursion, Visitor vs pattern-matching `switch`, validated building from rows, subtree access, path-copying moves with audit |
| `08-look-alikes` | [8. Behavioral Patterns in Java: Strategy, State and Template Method](https://architect-abhikul.blogspot.com/2026/12/behavioral-patterns-in-java-strategy.html) | Strategy as versioned pricing plans with a dated statutory rule, State as a pattern-matching payment lifecycle with compare-and-set and audit, Template Method for settlement files with validation, checksums and no truncation |
| `09-passing-work` | [9. Pipeline Patterns in Java: Chain of Responsibility and Pipes and Filters](https://architect-abhikul.blogspot.com/2026/12/pipeline-patterns-in-java-chain-of.html) | A versioned risk chain that fails closed and records every step, a refund approval route, and a type-checked reconciliation pipeline that runs in one thread or a thread per filter and accounts for every line |
| `10-undo-and-replay` | [10. Undo and Replay Patterns in Java: Command and Memento](https://architect-abhikul.blogspot.com/2026/12/undo-and-replay-patterns-in-java.html) | A merchant ledger driven by commands: idempotent retries, reversals instead of deletes, maker-checker approvals, an outbox for payouts, and recovery from a snapshot plus the log; undo and redo with opaque mementos |
| `11-telling-others` | [11. Notification Patterns in Java: Observer, Mediator and Publish-Subscribe](https://architect-abhikul.blogspot.com/2026/12/notification-patterns-in-java-observer.html) | In-process listeners that can't leak and can't break each other, a checkout form whose parts talk only to a mediator, and a topic with fan-out, order per key, retries, dead letters and idempotent subscribers, fed from an outbox; Spring's synchronous, async and after-commit listeners tested for real |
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
