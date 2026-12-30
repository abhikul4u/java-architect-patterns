# Post 8: Look-alikes

Code for **[Behavioral Patterns in Java: Strategy, State and Template Method](https://architect-abhikul.blogspot.com/2026/12/behavioral-patterns-in-java-strategy.html)** (the IRCTC train ticket). The three patterns draw almost the same class diagram; what differs is who decides the behavior and when. The running example is a payments platform: merchant pricing plans (Strategy), the life of a card payment (State) and the daily settlement file for each bank (Template Method).

| Package | What it shows |
|---|---|
| `strategy` | Pricing plans as a sealed set of records (`FlatRate`, `TieredRate`), loaded from configuration through a whitelist (`PlanRegistry`), versioned and never edited. A dated `StatutoryRule` wraps every plan, so a legal zero-fee rule (with separate limits for UPI and RuPay debit) applies whatever the plan, and an old payment is priced by the rule of its date. Every `Fee` records the plan id, version and rule that produced it |
| `state` | The payment lifecycle as one pure function over (state, event) with record patterns and guards (`Transitions`), the same lifecycle as classic State objects (`classic.PaymentContext`), and a `PaymentStore` that applies events with compare and set, ignores repeated event ids, refuses an id reused for a different event, and audits creation and every attempt, refused ones included |
| `template` | `SettlementFileTemplate` with a `final` `write`: validation, control total, the bank's header, lines and trailer, and a SHA-256 of the exact bytes. CSV fields neutralize spreadsheet formulas; fixed-width fields fail instead of truncating and refuse control characters that would start a new record. The same thing by composition (`SettlementFileWriter` with a `FileFormat`) writes identical bytes |

Tests worth reading first:

- `PaymentStoreTest`: two refunds racing for the same money, 200 times; exactly one wins every time.
- `TransitionsTest`: the classic State objects and the pattern-matching function agree on 2,000 random event sequences.
- `PricingTest`: the legal rule chosen by the payment's date, and a plan type in configuration that tries to name a Java class.
- `SettlementFileTest`: a merchant named `=HYPERLINK(...)`, an account number one character too long, and a batch that doesn't match the ledger.

```bash
mvn -pl 08-look-alikes -am test
```

Benchmarks (`LookalikesBenchmark` in `benchmarks`): a Strategy call site with one, two and four implementations against a sealed `switch`, the two State styles, and Template Method against composition.
