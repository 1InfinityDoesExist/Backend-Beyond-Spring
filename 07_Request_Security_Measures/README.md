# Request Security Measures — Spring Boot examples

Runnable demo of the core mechanism behind "Request Security Measures".

- **`request-gauntlet/`** — a plain-Java `main()` that runs each request through a defence-in-depth
  gauntlet: input validation (allow-list), per-client rate limiting (token bucket), HMAC request
  signing/verification, and replay protection (nonce + timestamp) plus idempotency keys for
  safe-to-retry, exactly-once-effect POSTs.

## Build & run

```bash
mvn -q -o compile
java -cp request-gauntlet/target/classes \
  com.codivora.education.backend.reqsec.RequestSecurityDemo
```

Aggregator POM: `packaging=pom`, parent `spring-boot-starter-parent:3.5.16`, Java 21, groupId
`com.codivora.education`.
