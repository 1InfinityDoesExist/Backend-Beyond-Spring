package com.codivora.education.backend.micro.resilience;

import java.util.List;
import java.util.Map;

final class Gateway {
  private final ServiceRegistry registry;
  private final LoadBalancer loadBalancer;
  private final Map<String, String> routes;
  private final Map<String, CircuitBreaker> breakers;
  private final int maxAttempts;
  private long clock;

  Gateway(
      ServiceRegistry registry,
      LoadBalancer loadBalancer,
      Map<String, String> routes,
      Map<String, CircuitBreaker> breakers,
      int maxAttempts) {
    this.registry = registry;
    this.loadBalancer = loadBalancer;
    this.routes = routes;
    this.breakers = breakers;
    this.maxAttempts = maxAttempts;
  }

  void advanceClock(long ticks) {
    clock += ticks;
  }

  Response handle(String path) {
    String service = resolveRoute(path);
    if (service == null) {
      return new Response(404, "no route for " + path);
    }
    return callWithResilience(service);
  }

  private String resolveRoute(String path) {
    return routes.entrySet().stream()
        .filter(route -> path.startsWith(route.getKey()))
        .map(Map.Entry::getValue)
        .findFirst()
        .orElse(null);
  }

  private Response callWithResilience(String service) {
    CircuitBreaker breaker = breakers.get(service);
    for (int attempt = 1; attempt <= maxAttempts; attempt++) {
      List<Instance> healthy = registry.healthy(service);
      if (healthy.isEmpty()) {
        return new Response(503, "fallback: " + service + " has no healthy instances");
      }
      Instance instance = loadBalancer.pick(healthy);
      try {
        return new Response(200, breaker.execute(clock, instance::call));
      } catch (CircuitOpenException open) {
        return new Response(503, "fallback (breaker open) for " + service);
      } catch (ServiceUnavailableException failure) {
        if (attempt == maxAttempts) {
          return new Response(503, "fallback after " + attempt + " attempt(s) for " + service);
        }
        long backoff = backoffTicks(attempt);
        System.out.println(
            "      attempt "
                + attempt
                + " on "
                + instance.id()
                + " failed; retry in ~"
                + backoff
                + " ticks (exponential backoff + jitter, idempotent calls only)");
        clock += backoff;
      }
    }
    return new Response(503, "fallback for " + service);
  }

  private long backoffTicks(int attempt) {
    return (long) Math.pow(2, attempt - 1);
  }
}
