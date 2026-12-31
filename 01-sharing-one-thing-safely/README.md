# Post 1: Sharing one thing safely

Code for **[Object Sharing Patterns in Java: Singleton, Multiton, Object Pool and Flyweight](https://architect-abhikul.blogspot.com/2026/12/singleton-vs-multiton-office-canteen.html)** (the office canteen).

| Package | What it shows |
|---|---|
| `singleton` | Three thread-safe singletons: enum (`PaymentIdGenerator`), holder idiom (`CurrencyCatalog`), double-checked locking with `volatile` (`FeatureSwitchboard`, including its "first caller wins" trap) |
| `multiton` | One instance per key: one client per acquiring bank, each with its own concurrency limit, built eagerly (`EnumMap`) or lazily (`computeIfAbsent`) |
| `pool` | A bounded object pool with leases, validation and a fail-fast timeout; one HikariCP pool per workload so reports cannot starve checkout; virtual threads limited by a semaphore instead of pooled |
| `flyweight` | Shared fee rules (intrinsic state) with the amount passed in (extrinsic state); a precompiled regex `Pattern` shared by all threads |
| `scopes` | Spring scopes: the prototype-inside-a-singleton bug and the `ObjectProvider` fix |

Tests in `src/test/java` prove each behavior, including the failure cases.
Benchmarks are in `../benchmarks` under `sharing`.

```bash
mvn -pl 01-sharing-one-thing-safely -am test
```
