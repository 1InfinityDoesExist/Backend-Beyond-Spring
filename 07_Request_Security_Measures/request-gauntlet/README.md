# Request security gauntlet — core mechanism demo

A runnable `main()` that runs each request through a defence-in-depth **gauntlet**: input validation
(allow-list) → per-client rate limit (token bucket) → HMAC signature verification → replay protection
(nonce + timestamp) → idempotency key. It mirrors the PDF's "one request, layered controls" model —
each layer covers what the others can't.

## What each class does

- **`Request`** — a signed request: `clientId`, `path`, `body`, `params`, `idempotencyKey`,
  `timestamp`, `nonce`, and `signature`. `canonical()` is the exact string the HMAC is computed over
  (everything but the signature).
- **`Client`** — signs a request: HMAC-SHA256 over the canonical string with the shared secret.
- **`Hmac`** — `sign`/`matches` (real `javax.crypto` HMAC-SHA256, constant-time compare).
- **`Validator`** — allow-lists each field by regex (`country` = `^[A-Z]{2}$`, `amount` numeric);
  anything not matching is rejected at the edge.
- **`TokenBucket`** — capacity `B`, refills `r` per tick; `tryConsume` allows a burst up to `B` and a
  sustained rate of `r`.
- **`RequestGuard`** — the gauntlet. `handle(request)` runs the checks in order and returns a
  `Response` (400/429/401/200). It keeps a token bucket **per client**, a set of **seen nonces**, and
  an **idempotency store** (key → response), plus a `charges` counter to prove exactly-once effect.
- **`RequestSecurityDemo`** — six scenarios.

## What the demo prints

1. **Valid request** clears every layer (200) — and prints the order of checks.
2. **Input validation** rejects a SQLi-shaped `country` value with 400 before it reaches any sink.
3. **Rate limit** — a burst of 3 passes, the 4th and 5th get 429, and after the bucket refills a later
   request passes again.
4. **HMAC signing** — an attacker who rewrites the body but keeps the signature is rejected (401).
5. **Replay protection** — a verbatim resend is rejected on the reused nonce, and an old captured
   request is rejected on the stale timestamp.
6. **Idempotency** — a legitimate retry (same `Idempotency-Key`, fresh nonce/signature) returns the
   stored response without reprocessing; the charge executes exactly once.

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp request-gauntlet/target/classes \
  com.codivora.education.backend.reqsec.RequestSecurityDemo
```

## Trade-offs & edge cases (from the PDF)

- **Never trust the client** — validate shape at the edge with an **allow-list** (a deny-list always
  misses one), and check integrity/authenticity with the signature.
- **Token bucket** gives a smooth average rate with a controlled burst; key by client (IP + account in
  production) and return 429 + Retry-After.
- **Nonce + timestamp** together stop replay: the timestamp window bounds how long a captured request
  is usable, the nonce stops re-use within that window.
- **Idempotency key** turns at-least-once delivery into an exactly-once effect for non-idempotent POSTs
  (money movement) — store the key atomically so concurrent retries don't both process.
