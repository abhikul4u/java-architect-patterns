# Post 7: Trees

Code for **[Tree Patterns in Java: Composite, Iterator and Visitor with Sealed Types](https://architect-abhikul.blogspot.com/2026/12/tree-patterns-in-java-composite.html)** (the India Post office hierarchy). The running example: a merchant hierarchy on a payments platform, from an enterprise through regions and stores down to payment terminals. One question ("what did this part of the business settle?", "what is its fee?") has to work on any node, the tree comes from database rows that may be wrong, managers may only see their own region, and stores move between regions.

| Package | What it shows |
|---|---|
| `model` | Composite with sealed types: `Node` permits `Branch` (`Group`, `Store`) and `Terminal`. The types make a terminal under a region impossible to write. Immutable records, siblings kept in id order, overflow checked |
| `ops` | The same monthly fee twice: a classic Visitor (`FeeVisitor`) and a pattern-matching `switch` over the sealed hierarchy (`Fees`), with no `default` so a new node type fails to compile |
| `walk` | Iterator: depth-first and breadth-first walks with their own stack or queue, so depth can't overflow the thread's stack, and a lazy stream that stops early |
| `build` | `TreeBuilder`: rows from a `merchant_node` table into a tree, rejecting missing parents, missing kinds or names, wrong kinds, duplicate ids, two roots, cycles, too many rows and too deep trees, all in one pass and without recursion |
| `access` | `TreeIndex` (parent links, depth, breadcrumb) and `ScopedReader`: a grant on a region covers everything under it, and "not yours" looks the same as "doesn't exist" |
| `change` | `MerchantTree`: moves by path copying (untouched subtrees are shared), optimistic concurrency with a version number, and an audit record per successful move |

Tests worth reading first:

- `DeepTreeTest`: a hierarchy 100,000 levels deep. The iterative walk totals it; the recursive Composite overflows the stack.
- `TreeBuilderTest`: six different data problems reported in one pass, and a cycle that every row-by-row check misses.
- `MerchantTreeTest`: what a move copies and what it shares, why readers of the old version are safe, how access follows a store to its new region, what the audit log records, and forty concurrent moves that all land.
- `FeesTest`: the Visitor and the `switch` agree on generated trees, and the fee for the small tree is worked out by hand.

```bash
mvn -pl 07-trees -am test
```

Benchmarks (`TreeBenchmark` in `benchmarks`): recursive Composite against the iterative walk, Visitor against `switch`, and one move by path copying against rebuilding the parent index.
