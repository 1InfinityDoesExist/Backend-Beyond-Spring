package com.codivora.education.backend.reqsec;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class RequestGuard {
  private final String secret;
  private final int bucketCapacity;
  private final double refillPerTick;
  private final long timestampWindow;
  private final Map<String, TokenBucket> buckets = new HashMap<>();
  private final Set<String> seenNonces = new HashSet<>();
  private final Map<String, Response> idempotencyStore = new HashMap<>();
  private long clock;
  private int charges;

  RequestGuard(String secret, int bucketCapacity, double refillPerTick, long timestampWindow) {
    this.secret = secret;
    this.bucketCapacity = bucketCapacity;
    this.refillPerTick = refillPerTick;
    this.timestampWindow = timestampWindow;
  }

  void advanceClock(long ticks) {
    clock += ticks;
  }

  int charges() {
    return charges;
  }

  Response handle(Request request) {
    Optional<String> invalid = Validator.validate(request.params());
    if (invalid.isPresent()) {
      return new Response(400, "input validation: " + invalid.get());
    }
    TokenBucket bucket =
        buckets.computeIfAbsent(
            request.clientId(), id -> new TokenBucket(bucketCapacity, refillPerTick));
    if (!bucket.tryConsume(clock)) {
      return new Response(
          429, "rate limit exceeded for " + request.clientId() + " (token bucket empty)");
    }
    if (!Hmac.matches(secret, request.canonical(), request.signature())) {
      return new Response(401, "HMAC signature mismatch (tampered or wrong key)");
    }
    if (Math.abs(clock - request.timestamp()) > timestampWindow) {
      return new Response(
          401,
          "stale timestamp "
              + request.timestamp()
              + " (outside +/-"
              + timestampWindow
              + " of "
              + clock
              + ")");
    }
    if (!seenNonces.add(request.nonce())) {
      return new Response(401, "replayed nonce " + request.nonce() + " (already seen)");
    }
    Response cached = idempotencyStore.get(request.idempotencyKey());
    if (cached != null) {
      return new Response(cached.status(), cached.body() + " [idempotent replay: NOT reprocessed]");
    }
    Response processed = process(request);
    idempotencyStore.put(request.idempotencyKey(), processed);
    return processed;
  }

  private Response process(Request request) {
    charges++;
    return new Response(
        200, "charged " + request.params().get("amount") + " (charge #" + charges + ")");
  }
}
