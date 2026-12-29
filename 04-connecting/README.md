# Post 4: Connecting

Code for **[Structural Patterns in Java: Adapter, Facade, Bridge and Hexagonal Architecture](https://architect-abhikul.blogspot.com/2026/12/structural-patterns-in-java-adapter.html)** (the bank branch).

| Package | What it shows |
|---|---|
| `core` | The domain: `Payment`, the `PaymentService` use case and its ports (`PaymentGateway`, `PaymentRepository`). It depends on nothing outside itself |
| `vendor` | Two stand-in bank SDKs with very different styles: string maps with ISO 8583-style codes, and typed records with exceptions |
| `adapters` | Adapters that make each bank look like our `PaymentGateway`, translating paise, response codes and outages; an in-memory repository |
| `checkout` | A Facade: one `placeOrder` call that reserves stock, pays, sends a receipt, and releases the stock if payment fails |
| `notify` | A Bridge: messages (OTP, receipt, refund alert) and channels (SMS, email, WhatsApp) vary independently. The SMS channel knows that one rupee sign switches a message to UCS-2 and cuts it to 70 characters |

`ArchitectureTest` uses ArchUnit to fail the build if the domain depends on adapters, if vendor types leak past their adapter, or if modules form a cycle.

```bash
mvn -pl 04-connecting -am test
```
