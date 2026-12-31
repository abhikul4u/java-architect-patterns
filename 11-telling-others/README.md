# Post 11: Telling others

Code for **[Notification Patterns in Java: Observer, Mediator and Publish-Subscribe](https://architect-abhikul.blogspot.com/2026/12/notification-patterns-in-java-observer.html)**. When a payment is captured, many parties need to know: the merchant's webhook, the receipt, loyalty points, analytics, a cache. The question is who calls whom, on which thread, inside which transaction, and what happens when one of them is slow or down.

| Package | What it shows |
|---|---|
| `events` | `PaymentEvent`, a sealed set of immutable records (captured, refunded, failed). They carry ids, not personal data, and refuse bad values when built |
| `observer` | `LocalEvents`: Observer inside one process. Subscribing returns a `Subscription` to close, so listeners can't outlive their owners; one failing listener doesn't stop the others and is reported by exception type only; delivery works on a snapshot; `publish` runs listeners on the caller's thread, `publishAsync` hands them to an executor and sends failures to a sink |
| `classic` | The textbook subject, `LiveTotals`, and a dashboard `TotalsWidget` that subscribes in its constructor: the lapsed-listener leak, and the try-with-resources fix |
| `mediator` | `CheckoutForm`, the mediator for four parts (method picker, offer box, "save this card", Pay button) that never refer to each other. A card-only offer, a minimum order, a cap and explicit consent to save a card are all rules in one place |
| `pubsub` | `Topic`: every subscription gets its own copy in its own queues; order is kept per key, not overall; failures are retried in place and then dead-lettered; a full queue becomes a dead letter, never a silent drop. `IdempotentHandler` makes a subscriber safe to deliver to twice |
| `checkout` | `PaymentService` decides who hears what: the balance changes in the same transaction (a direct call, not an event); other services hear through the `Outbox` and `OutboxRelay`; local listeners run after the transaction and can't undo the payment |

Tests worth reading first:

- `SpringEventsTest`: a real Spring context. A plain `@EventListener` runs on the publisher's thread and its exception rolls back the publisher's transaction; an `@Async` one runs elsewhere; a `@TransactionalEventListener` runs only after commit, and not at all without a transaction.
- `TopicTest`: fan-out, order per key with 40 publishers, retries and a poison message, a slow subscriber that slows nobody, a full queue, a closed subscription.
- `PaymentServiceTest`: a relay that crashes after publishing sends again, and the subscriber handles each event once.
- `LapsedListenerTest`: 10,000 page views leave 10,000 listeners behind, all still called; closed ones leave none.

```bash
mvn -pl 11-telling-others -am test
```

Benchmarks (`TellingBenchmark` in `benchmarks`): five direct calls against a synchronous and an asynchronous publish to five listeners, one update with 10 and with 10,000 leaked listeners, and the round trip of one message through a topic to a subscriber's thread.
