package com.codivora.education.backend.devops.rollout;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public final class RolloutDemo {
  private static final int REPLICAS = 4;

  private RolloutDemo() {}

  public static void main(String[] args) {
    rollingUpdate();
    blueGreen();
    canary();
    probes();
    dbInLivenessTrap();
  }

  private static void rollingUpdate() {
    System.out.println(
        "=== A. Rolling update (K8s default): replace pods in waves, readiness-gated ===");
    System.out.println(
        "  maxSurge=1, maxUnavailable=1; old+new must coexist (backward-compatible API + schema)");
    List<Pod> v1 = pods("v1", REPLICAS);
    List<Pod> v2 = new ArrayList<>();
    System.out.println("  start: v1=" + readyCount(v1) + " ready, v2=0");
    IntStream.rangeClosed(1, REPLICAS)
        .forEach(
            wave -> {
              v2.add(new Pod("v2-" + (wave - 1), "v2").becomeReady());
              v1.remove(v1.size() - 1);
              System.out.println(
                  "  wave "
                      + wave
                      + ": surge +1 v2 (passes readiness), retire 1 v1 -> v1="
                      + readyCount(v1)
                      + " ready, v2="
                      + readyCount(v2)
                      + " ready");
            });
    System.out.println(
        "  done: all "
            + readyCount(v2)
            + " pods on v2, zero downtime (each new pod gated by readiness)");
  }

  private static void blueGreen() {
    System.out.println(
        "\n=== B. Blue-green: stand up a full v2 env, flip the router, rollback in seconds ===");
    pods("v1", REPLICAS);
    String router = "blue (v1)";
    System.out.println("  serving via " + router + " (3 ready)");
    pods("v2", REPLICAS);
    System.out.println("  green (v2) stood up full-size and smoke-tested (2x infra briefly)");
    router = "green (v2)";
    System.out.println("  flip router -> now serving " + router + " (instant cutover)");
    router = "blue (v1)";
    System.out.println("  problem found -> flip back -> " + router + " (rollback in seconds)");
  }

  private static void canary() {
    System.out.println(
        "\n=== C. Canary: shift a little real traffic to v2, gate on metrics, auto-rollback ===");
    runCanary("healthy v2", 0.2, 118);
    runCanary("bad v2", 4.7, 540);
  }

  private static void runCanary(String label, double errorRatePercent, int p99Millis) {
    System.out.println("  -- " + label + " (gate: error rate <= 1.0%, p99 <= 300ms) --");
    int[] steps = {5, 25, 50, 100};
    for (int weight : steps) {
      if (errorRatePercent > 1.0 || p99Millis > 300) {
        System.out.println(
            "    v2 at "
                + weight
                + "% -> error="
                + errorRatePercent
                + "%, p99="
                + p99Millis
                + "ms BREACHES gate -> AUTO-ROLLBACK to 0% (no human needed)");
        return;
      }
      System.out.println(
          "    v2 at "
              + weight
              + "% -> error="
              + errorRatePercent
              + "%, p99="
              + p99Millis
              + "ms within gate -> promote");
    }
    System.out.println("    v2 fully promoted to 100% (metric gates made it safe)");
  }

  private static void probes() {
    System.out.println("\n=== D. Probes: liveness RESTARTS, readiness ROUTES ===");
    List<Pod> pods = pods("v1", 3);
    System.out.println("  endpoints (ready pods) = " + readyIds(pods));
    pods.get(0).failReadiness();
    System.out.println(
        "  "
            + pods.get(0).id()
            + " fails READINESS -> removed from Service endpoints (NO restart); endpoints = "
            + readyIds(pods));
    pods.get(0).becomeReady();
    System.out.println(
        "  "
            + pods.get(0).id()
            + " warms up, passes readiness -> rejoins; endpoints = "
            + readyIds(pods));
    pods.get(1).restart();
    System.out.println(
        "  "
            + pods.get(1).id()
            + " fails LIVENESS -> kubelet RESTARTS it (restarts="
            + pods.get(1).restarts()
            + "), pod re-boots");
    pods.get(1).becomeReady();
    System.out.println("  " + pods.get(1).id() + " ready again; endpoints = " + readyIds(pods));
  }

  private static void dbInLivenessTrap() {
    System.out.println(
        "\n=== E. The trap: a DB dependency in the LIVENESS probe causes a restart storm ===");
    List<Pod> liveness = pods("v1", 3);
    liveness.forEach(Pod::restart);
    System.out.println(
        "  DB blips + liveness checks the DB -> ALL "
            + liveness.size()
            + " pods fail liveness -> ALL RESTART (restarts=1) -> cold caches + connection stampede = a blip became an OUTAGE");
    List<Pod> readiness = pods("v1", 3);
    readiness.forEach(Pod::failReadiness);
    System.out.println(
        "  same DB blip but liveness stays dumb, readiness checks the DB -> all "
            + readiness.size()
            + " pods leave endpoints, ZERO restarts; they rejoin when the DB recovers");
    System.out.println(
        "  lesson: dependencies belong in READINESS; liveness must test only what a restart can fix");
  }

  private static List<Pod> pods(String version, int count) {
    return IntStream.range(0, count)
        .mapToObj(index -> new Pod(version + "-" + index, version).becomeReady())
        .collect(Collectors.toCollection(ArrayList::new));
  }

  private static long readyCount(List<Pod> pods) {
    return pods.stream().filter(Pod::ready).count();
  }

  private static List<String> readyIds(List<Pod> pods) {
    return pods.stream().filter(Pod::ready).map(Pod::id).toList();
  }
}
