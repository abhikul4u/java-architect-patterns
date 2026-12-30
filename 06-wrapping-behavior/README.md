# Post 6: Wrapping behavior

Code for **[Wrapper Patterns in Java: Decorator, Proxy and Interceptor](https://architect-abhikul.blogspot.com/2026/12/wrapper-patterns-in-java-decorator.html)** (the Passport Seva Kendra). The running example: a merchant settlement-statement service, wrapped with timing, caching, access checks, validation and masked logging, while the service itself knows nothing about any of them.

| Package | What it shows |
|---|---|
| `core` | The service interface (`MerchantStatements`) with parameter constraints, a stand-in database, and who the caller is (`CurrentCaller`, a ThreadLocal with a note on `ScopedValue` in Java 25) |
| `decorate` | Hand-written wrappers: a timing Decorator, a caching proxy that caches closed months only (one query per key, no lock held during it, failures not cached), a protection proxy that fails closed, and a virtual proxy that builds a yearly report once, lazily, safely under virtual threads |
| `intercept` | A JDK dynamic proxy with an interceptor chain: logging that masks every parameter unless it is marked `@LogSafe`, and Bean Validation of method parameters, the same thing Spring's `@Validated` does |
| `selfcall` | A plain class that shows why `this.method()` skips Spring's proxy |

Tests worth reading first:

- `WrapperOrderTest`: the same three wrappers in two orders; one order lets a merchant read another merchant's statement.
- `SelfInvocationTest`: real Spring AOP (`ProxyFactory`, no container) proving self-invocation skips the advice.
- `InterceptorsTest`: order, short-circuit, unwrapped exceptions, default methods, `equals` and `hashCode`, masking, validation.

```bash
mvn -pl 06-wrapping-behavior -am test
```
