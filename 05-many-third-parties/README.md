# Post 5: Talking to many third parties

Code for **Integration Patterns in Java: Canonical Data Model, Message Translator, Normalizer and Webhooks** (the CA's office at tax time). The running example: three courier partners, three formats, one shipment status.

| Package | What it shows |
|---|---|
| `canonical` | The Canonical Data Model: a small `ShipmentEvent` record and our own `ShipmentStatus`, including a deliberate `UNKNOWN` |
| `partners` | Stand-ins for three couriers: numeric codes with epoch milliseconds; short codes with local time and no zone; and two live schema versions |
| `translate` | One Message Translator per partner, and a Normalizer that routes each message by the partner it came from. Courier C's translator is a Tolerant Reader for v1 and v2 that rejects versions it doesn't know |
| `tracking` | The domain: current status per shipment from canonical events only. It drops duplicates, ignores events older than the current state, and never leaves a final state automatically |
| `webhook` | Signature checks done properly (raw bytes, constant-time comparison, replay window, secret rotation), a receiver that only verifies and stores, and an inbox processor that parks what it can't read |
| `contract` | Consumer-driven contracts: only the fields and statuses we rely on, checked against each partner's published samples |

`ArchitectureTest` fails the build if the domain sees a partner format, if translators know about HTTP, or if packages form a cycle. That is the anti-corruption layer, enforced.

```bash
mvn -pl 05-many-third-parties -am test
```
