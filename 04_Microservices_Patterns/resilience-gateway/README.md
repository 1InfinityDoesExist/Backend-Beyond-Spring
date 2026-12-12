# Gateway + discovery + resilience ladder — core mechanism demo

A runnable `main()` that models the microservices **edge and sync-call plumbing**: an API gateway
routing to services found through a **service registry**, with the resilience ladder — **timeout →
retry (backoff + jitter) → circuit breaker → fallback** — guarding every call. It mirrors the PDF's
discovery, gateway, and resilience-ladder deep dives.

## What each class does

- **`ServiceRegistry`** — the phone book: `register` an `Instance`, look up `healthy(serviceName)`,
  and `markDown` an instance whose health check failed. Discovery without eviction just routes to
  corpses, so `healthy` filters them out.
- **`Instance`** — one live service instance (name, id, a `CallHandler` that does the work and may
  throw `ServiceUnavailableException`), plus a health flag.
- **`LoadBalancer`** — client-side round-robin over the healthy instances.
- **`CircuitBreaker`** — the state machine: `CLOSED` normally; after `failureThreshold` consecutive
  failures it trips to `OPEN` and fails fast (no threads wasted); after `cooldownTicks` it goes
  `HALF_OPEN` and lets one probe through — success closes it, failure reopens it. Transitions are
  printed.
- **`Gateway`** — the single front door. `handle(path)` resolves the route to a service, then calls
  `callWithResilience`: pick a healthy instance, run it through the breaker, **retry** transient
  failures with exponential backoff, and return a **fallback** `Response` when the breaker is open or
  attempts are exhausted.
- **`FlakyBackend`** / **`ToggleBackend`** — controllable downstreams (fail the first N calls; toggle
  up/down) that drive the retry and circuit-breaker scenarios deterministically.

## What the demo prints

1. **Discovery + load balancing** — three `orders` instances register; one fails its health check and
   is evicted; the round-robin then only picks the survivors.
2. **Gateway routing** — `/orders/*` and `/pay/*` route to their services; an unknown path returns
   404.
3. **Retry with backoff** — a backend that fails twice then succeeds is retried (backoff `1, 2, 4 …`
   ticks) until it returns 200; a permanently-failing one exhausts the attempts and gets a 503
   fallback.
4. **Circuit breaker** — three failures trip `CLOSED → OPEN`; the next call fails fast without touching
   the backend; after the cooldown a `HALF_OPEN` probe succeeds and the breaker returns to `CLOSED`.

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp resilience-gateway/target/classes \
  com.codivora.education.backend.micro.resilience.ResilienceDemo
```

## Trade-offs & edge cases (from the PDF)

- **Health checks make discovery safe** — a registry that never evicts is just a faster way to hit
  dead instances.
- **The gateway owns cross-cutting concerns** (routing, and here the resilience ladder) but no business
  logic, or it becomes a mini-monolith.
- **Retry only idempotent calls** — retrying a charge double-charges; retry needs backoff **and** a
  breaker, or a struggling dependency gets hammered by a retry storm.
- **A circuit breaker stops the cascade**: OPEN fails fast so a slow dependency can't fill the caller's
  thread pool (the reason a slow service is worse than a dead one).
