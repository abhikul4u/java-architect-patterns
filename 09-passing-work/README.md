# Post 9: Passing work along

Code for **Chain of Responsibility and Pipes and Filters in Java** (the bank counter and the milk dairy). Both patterns pass work from one small step to the next. In a chain, any link may stop the request, and the work ends there. In a pipeline, every item goes through every filter that does not drop it, and each filter changes it a little. The running example is a payments platform: risk checks before a payment is authorized, the route a refund takes for approval, and the bank's daily reconciliation file.

| Package | What it shows |
|---|---|
| `chain` | `RiskChain`: an immutable, versioned, ordered list of `RiskCheck`s. A check can only stop a payment (`Decision.Review` or `Decision.Decline`); only the chain allows one, after every check has passed. Every step goes into the audit trail, and a check that throws or returns null sends the payment to review, never to allow. `VelocityCheck` keeps state and runs last. `classic.LinkedCheck` is the textbook linked form, for comparison |
| `approval` | `ApprovalRoute`: the classic form, where a refund goes up the levels until one may approve it. Limits must rise, an amount above the top level is refused, and nobody approves their own refund |
| `pipeline` | A generic, type-checked `Pipeline` of `Filter`s. Each filter returns `Ok`, `Skip` (expected, counted) or `Reject` (bad input). Every dropped item keeps its line number, filter and reason, and `Run.balanced()` checks that every item read was accepted or dropped. The same pipeline runs in one thread or with one virtual thread per filter, joined by bounded queues; a filter that throws rejects one item, and a stage that dies stops the run instead of hanging it |
| `recon` | The reconciliation file: `ParseLine` (refuses long lines and control characters first), `ValidateRecord`, `DedupeByUtr` (stateful: one per file), `MatchLedger` |

Tests worth reading first:

- `RiskChainTest`: a check that times out, the classic and list chains agreeing on 2,000 random payments, and 200 concurrent attempts against a velocity limit of 100.
- `ReconciliationTest`: one file with every kind of bad line, the concurrent run matching the sequential run on 20,000 lines, and a stage that dies.
- `ApprovalRouteTest`: the boundaries between levels, and a lead approving their own refund.

```bash
mvn -pl 09-passing-work -am test
```

Benchmarks (`PassingBenchmark` in `benchmarks`): the list chain against the linked chain and an if/else, cheap check first against expensive check first, and a 10,000-line file in one thread, with a thread per filter, and as a hand-written loop.
