package com.codivora.education.backend.micro.resilience;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

public final class ResilienceDemo {
  private ResilienceDemo() {}

  public static void main(String[] args) {
    discoveryAndLoadBalancing();
    gatewayRouting();
    retryWithBackoff();
    circuitBreaker();
  }

  private static void discoveryAndLoadBalancing() {
    System.out.println(
        "=== A. Service registry + discovery: instances are cattle, health checks evict corpses ===");
    ServiceRegistry registry = new ServiceRegistry();
    registry.register(new Instance("orders", "orders-1", () -> "ok from orders-1"));
    registry.register(new Instance("orders", "orders-2", () -> "ok from orders-2"));
    registry.register(new Instance("orders", "orders-3", () -> "ok from orders-3"));
    System.out.println("  registered; healthy 'orders' -> " + registry.healthyIds("orders"));
    registry.markDown("orders", "orders-2");
    System.out.println(
        "  orders-2 failed its health check -> healthy 'orders' -> "
            + registry.healthyIds("orders"));
    LoadBalancer loadBalancer = new LoadBalancer();
    List<String> picks =
        IntStream.range(0, 4)
            .mapToObj(i -> loadBalancer.pick(registry.healthy("orders")).id())
            .toList();
    System.out.println("  client-side round-robin over survivors -> " + picks);
  }

  private static void gatewayRouting() {
    System.out.println(
        "\n=== B. API gateway: one front door, path-based routing via discovery ===");
    ServiceRegistry registry = new ServiceRegistry();
    registry.register(new Instance("orders", "orders-1", () -> "order #42 = SHIPPED"));
    registry.register(new Instance("payments", "payments-1", () -> "payment #99 = CAPTURED"));
    Gateway gateway =
        new Gateway(
            registry,
            new LoadBalancer(),
            Map.of("/orders", "orders", "/pay", "payments"),
            Map.of(
                "orders", new CircuitBreaker("orders", 3, 10),
                "payments", new CircuitBreaker("payments", 3, 10)),
            3);
    print("GET /orders/42", gateway.handle("/orders/42"));
    print("GET /pay/99", gateway.handle("/pay/99"));
    print("GET /unknown", gateway.handle("/unknown"));
  }

  private static void retryWithBackoff() {
    System.out.println(
        "\n=== C. Retry with exponential backoff + jitter (transient blips, idempotent calls) ===");
    ServiceRegistry registry = new ServiceRegistry();
    registry.register(
        new Instance("recommendations", "recs-1", new FlakyBackend(2, "recs = [a, b, c]")));
    Gateway gateway =
        new Gateway(
            registry,
            new LoadBalancer(),
            Map.of("/recommendations", "recommendations"),
            Map.of("recommendations", new CircuitBreaker("recommendations", 9, 10)),
            4);
    print(
        "GET /recommendations/1 (fails twice, then succeeds)",
        gateway.handle("/recommendations/1"));

    ServiceRegistry dead = new ServiceRegistry();
    dead.register(new Instance("recommendations", "recs-x", new FlakyBackend(99, "never")));
    Gateway gateway2 =
        new Gateway(
            dead,
            new LoadBalancer(),
            Map.of("/recommendations", "recommendations"),
            Map.of("recommendations", new CircuitBreaker("recommendations", 9, 10)),
            3);
    print(
        "GET /recommendations/2 (always fails -> fallback)", gateway2.handle("/recommendations/2"));
  }

  private static void circuitBreaker() {
    System.out.println("\n=== D. Circuit breaker: CLOSED -> OPEN -> HALF_OPEN -> CLOSED ===");
    ServiceRegistry registry = new ServiceRegistry();
    ToggleBackend backend = new ToggleBackend("recs = [x, y, z]");
    backend.setDown(true);
    registry.register(new Instance("recommendations", "recs-1", backend));
    Gateway gateway =
        new Gateway(
            registry,
            new LoadBalancer(),
            Map.of("/recommendations", "recommendations"),
            Map.of("recommendations", new CircuitBreaker("recommendations", 3, 10)),
            1);
    print("call 1 (down)", gateway.handle("/recommendations/1"));
    print("call 2 (down)", gateway.handle("/recommendations/1"));
    print("call 3 (down -> trips breaker)", gateway.handle("/recommendations/1"));
    print(
        "call 4 (breaker OPEN -> fail fast, no backend call)",
        gateway.handle("/recommendations/1"));
    gateway.advanceClock(10);
    backend.setDown(false);
    print(
        "call 5 after cooldown (HALF_OPEN probe, backend recovered)",
        gateway.handle("/recommendations/1"));
    print("call 6 (breaker CLOSED again)", gateway.handle("/recommendations/1"));
  }

  private static void print(String label, Response response) {
    System.out.println("  " + label + " -> " + response.status() + " " + response.body());
  }
}
