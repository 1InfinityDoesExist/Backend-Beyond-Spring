# Microservices Patterns — Spring Boot examples

Runnable demos of the core mechanisms behind "Microservices Patterns".

- **`resilience-gateway/`** — a plain-Java `main()` for the edge and sync-call plumbing: an API gateway
  routing to services found via a service registry (with health-check eviction and client-side
  round-robin load balancing), guarded by the resilience ladder — retry with exponential backoff, and a
  circuit breaker cycling CLOSED → OPEN → HALF_OPEN → CLOSED — with graceful fallbacks.
- **`saga-orchestration/`** — a plain-Java `main()` for the distributed transaction: an orchestrated
  saga (Order → Inventory → Payment) with compensating actions run in reverse on failure, plus
  idempotent steps for at-least-once retries.

## Build & run

```bash
mvn -q -o compile
java -cp resilience-gateway/target/classes \
  com.codivora.education.backend.micro.resilience.ResilienceDemo
java -cp saga-orchestration/target/classes \
  com.codivora.education.backend.micro.saga.SagaDemo
```

Aggregator POM: `packaging=pom`, parent `spring-boot-starter-parent:3.5.16`, Java 21, groupId
`com.codivora.education`.
