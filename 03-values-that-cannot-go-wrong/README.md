# Post 3: Values that can't go wrong

Code for **[Value Objects in Java: Immutable Object, Money Pattern and Null Object](https://architect-abhikul.blogspot.com/2026/12/value-objects-in-java-immutable-object.html)** (the rupee note).

| Package | What it shows |
|---|---|
| `money` | `Money`: a long amount in minor units plus a `Currency`; no silent rounding, no currency mixing, overflow checks, allocation that never loses a paisa, explicit rounding modes, and Indian lakh grouping (which the JDK's formatter can't do). `GstInvoice` shows how rounding CGST and SGST separately loses a paisa |
| `primitives` | Domain primitives that replace bare strings: `MerchantId`, `UpiId` (normalized), `Gstin` |
| `immutable` | An immutable `Order` with defensive copies and withers; a mutable `HashMap` key that gets lost, kept on purpose as the anti-pattern |
| `absent` | Null Object (`Discount.NONE`) and `Optional`, and when to use which |

```bash
mvn -pl 03-values-that-cannot-go-wrong -am test
```
