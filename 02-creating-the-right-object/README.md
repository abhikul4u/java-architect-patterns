# Post 2: Creating the right object

Code for **[Creational Design Patterns in Java: Factory, Builder and Prototype](https://architect-abhikul.blogspot.com/2026/12/creational-design-patterns-in-java.html)** (the neighborhood tailor).

| Package | What it shows |
|---|---|
| `factory` | A static factory with an exhaustive `switch` over an enum, a sealed `PaymentProcessor` hierarchy with pattern matching, and a supplier registry that refuses to start with a gap |
| `family` | Abstract Factory: sandbox and live partner integrations that can only be created as a whole family, so test and real endpoints never mix |
| `builder` | An immutable `PaymentRequest` whose `build()` validates everything and reports all problems at once; a record with compact-constructor validation (often enough); a step builder that enforces required fields at compile time |
| `prototype` | Copying a receipt template: the shallow `Object.clone()` bug that shares one list, and an explicit `copy()` that fixes it |

Tests in `src/test/java` prove each behavior, including the failure cases.
Benchmarks are in `../benchmarks` under `creating`.

```bash
mvn -pl 02-creating-the-right-object -am test
```
