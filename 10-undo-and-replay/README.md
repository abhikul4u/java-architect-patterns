# Post 10: Actions you can undo and replay

Code for **[Undo and Replay Patterns in Java: Command and Memento](https://architect-abhikul.blogspot.com/2026/12/undo-and-replay-patterns-in-java.html)**. A command is an instruction written down as data, so it can be validated, queued, approved, logged, retried and replayed. A memento is a saved state that only its owner can read, so it can be restored later. The running example is a payments platform: the merchant ledger, where nothing is ever deleted and "undo" is a new, opposite entry; and the merchant's settlement settings, edited on a dashboard with undo and redo.

| Package | What it shows |
|---|---|
| `ledger` | `Command`, a sealed set of records (credit, payout, place and release a hold, reverse). `Ledger.apply` checks a command completely before changing anything and returns side effects instead of performing them. `LedgerService` applies one command at a time, treats a retried id as a duplicate and an id reused for a different command as a rejection, logs every applied command and records its payouts in the outbox in the same step, keeps every rejection, and leaves sending to a separate sender that confirms each payout with `markSent`, so a crash while sending never loses one. `Snapshot` is a memento of the books; `recover` replays the tail of the log after it, with the same rules and no side effects |
| `approval` | `ApprovalQueue`: commands above a threshold, and every reversal, wait for a second person. Nobody approves their own command, and every decision is recorded |
| `editor` | `SettingsEditor` (originator), its opaque `Memento`, and `History` (caretaker) with bounded undo and redo. Settings are immutable, so a memento is a reference to the old value; a memento can't be restored into another merchant's editor; and the bank account is a vault token, never a number |
| `classic` | A 10,000-entry mutable `RateCard`, undone two ways: a full snapshot, and `RateEdits`, the textbook undoable command that remembers only the value it replaced |

Tests worth reading first:

- `LedgerServiceTest`: 20,000 random commands replayed from scratch and from a mid-way snapshot to the same books, with nothing added to the outbox; a sender that crashes after paying; retries; reversal rules; overflow; a rejected command that changes nothing; a gap in the log; 8 threads with retries.
- `ApprovalQueueTest`: large commands and all reversals wait; nobody approves their own; a waiting id can't be swapped.
- `HistoryTest`: undo, redo, limits, invalid edits, and a check that the caretaker can't read a memento.

```bash
mvn -pl 10-undo-and-replay -am test
```

Benchmarks (`UndoBenchmark` in `benchmarks`): recovery of 100,000 commands from the full log and from a late snapshot, the cost of taking the snapshot, one live command, and undo by reference, by full snapshot and by command.
