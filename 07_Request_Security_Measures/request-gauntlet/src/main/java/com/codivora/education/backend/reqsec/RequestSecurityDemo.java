package com.codivora.education.backend.reqsec;

import java.util.Map;
import java.util.stream.IntStream;

public final class RequestSecurityDemo {
  private static final String SECRET = "shared-hmac-secret-between-client-and-server";
  private static final Map<String, String> VALID_PARAMS = Map.of("country", "US", "amount", "500");

  private RequestSecurityDemo() {}

  public static void main(String[] args) {
    happyPath();
    inputValidation();
    rateLimit();
    hmacTamper();
    replayProtection();
    idempotency();
  }

  private static void happyPath() {
    System.out.println("=== A. A valid request clears the whole gauntlet ===");
    RequestGuard guard = new RequestGuard(SECRET, 10, 1.0, 30);
    Client client = new Client("app-1", SECRET);
    Request request = client.build("/charges", "amount=500", VALID_PARAMS, "idem-1", 0, "nonce-1");
    print("valid signed request", guard.handle(request));
    System.out.println(
        "  order of checks: validate -> rate-limit -> HMAC verify -> replay (timestamp+nonce) -> idempotency");
  }

  private static void inputValidation() {
    System.out.println(
        "\n=== B. Input validation (allow-list): a SQLi-shaped value is rejected at the door ===");
    RequestGuard guard = new RequestGuard(SECRET, 10, 1.0, 30);
    Client client = new Client("app-1", SECRET);
    Map<String, String> evil = Map.of("country", "'; DROP TABLE users; --", "amount", "500");
    Request request = client.build("/charges", "amount=500", evil, "idem-2", 0, "nonce-2");
    print("country = SQLi payload", guard.handle(request));
  }

  private static void rateLimit() {
    System.out.println(
        "\n=== C. Per-client rate limit (token bucket): burst B=3, refill 1/tick ===");
    RequestGuard guard = new RequestGuard(SECRET, 3, 1.0, 10_000);
    Client client = new Client("app-1", SECRET);
    IntStream.rangeClosed(1, 5)
        .forEach(
            i -> {
              Request request =
                  client.build(
                      "/charges", "amount=500", VALID_PARAMS, "idem-c" + i, 0, "nonce-c" + i);
              print("request " + i, guard.handle(request));
            });
    guard.advanceClock(2);
    Request afterRefill =
        client.build("/charges", "amount=500", VALID_PARAMS, "idem-c6", 0, "nonce-c6");
    print("after clock +2 (bucket refilled 2)", guard.handle(afterRefill));
  }

  private static void hmacTamper() {
    System.out.println("\n=== D. HMAC request signing: a tampered body fails verification ===");
    RequestGuard guard = new RequestGuard(SECRET, 10, 1.0, 10_000);
    Client client = new Client("app-1", SECRET);
    Request signed = client.build("/charges", "amount=500", VALID_PARAMS, "idem-d", 0, "nonce-d");
    Request tampered =
        new Request(
            signed.clientId(),
            signed.path(),
            "amount=999999",
            signed.params(),
            signed.idempotencyKey(),
            signed.timestamp(),
            signed.nonce(),
            signed.signature());
    print("attacker rewrites body to amount=999999, keeps signature", guard.handle(tampered));
  }

  private static void replayProtection() {
    System.out.println(
        "\n=== E. Replay protection (nonce + timestamp): captured requests can't be re-sent ===");
    RequestGuard guard = new RequestGuard(SECRET, 10, 1.0, 30);
    Client client = new Client("app-1", SECRET);
    Request request = client.build("/charges", "amount=500", VALID_PARAMS, "idem-e", 0, "nonce-e");
    print("first send", guard.handle(request));
    print("verbatim replay (same nonce)", guard.handle(request));
    guard.advanceClock(100);
    Request stale = client.build("/charges", "amount=500", VALID_PARAMS, "idem-e2", 0, "nonce-e2");
    print("old captured request (timestamp 0, now 100)", guard.handle(stale));
  }

  private static void idempotency() {
    System.out.println("\n=== F. Idempotency key: a safe retry charges exactly once ===");
    RequestGuard guard = new RequestGuard(SECRET, 10, 1.0, 10_000);
    Client client = new Client("app-1", SECRET);
    Request first = client.build("/charges", "amount=500", VALID_PARAMS, "idem-f", 0, "nonce-f1");
    print("POST /charges (response lost in transit)", guard.handle(first));
    Request retry = client.build("/charges", "amount=500", VALID_PARAMS, "idem-f", 1, "nonce-f2");
    print("client retries: same Idempotency-Key, fresh nonce/signature", guard.handle(retry));
    System.out.println(
        "  total charges executed = "
            + guard.charges()
            + " (at-least-once delivery -> exactly-once effect)");
  }

  private static void print(String label, Response response) {
    System.out.println("  " + label + " -> " + response.status() + " " + response.body());
  }
}
