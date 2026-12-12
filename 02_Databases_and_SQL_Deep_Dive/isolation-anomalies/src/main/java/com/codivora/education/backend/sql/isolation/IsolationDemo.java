package com.codivora.education.backend.sql.isolation;

import java.util.List;

public final class IsolationDemo {
  private IsolationDemo() {}

  public static void main(String[] args) {
    dirtyReadNarrative();
    nonRepeatableReadNarrative();
    phantomReadNarrative();
    anomalyLadder();
  }

  private static void dirtyReadNarrative() {
    System.out.println("=== A. Dirty read: seeing another transaction's UNCOMMITTED write ===");
    Database database = new Database();
    database.seed("balance", 100);
    Transaction writer = database.begin(IsolationLevel.READ_COMMITTED);
    writer.write("balance", 999);
    Transaction reader = database.begin(IsolationLevel.READ_UNCOMMITTED);
    int seen = reader.read("balance").orElseThrow();
    writer.rollback();
    System.out.println(
        "  READ UNCOMMITTED reader saw balance="
            + seen
            + " then the writer ROLLED BACK -> that value never existed (DIRTY)");
    Database safe = new Database();
    safe.seed("balance", 100);
    Transaction w2 = safe.begin(IsolationLevel.READ_COMMITTED);
    w2.write("balance", 999);
    Transaction r2 = safe.begin(IsolationLevel.READ_COMMITTED);
    System.out.println(
        "  READ COMMITTED reader saw balance="
            + r2.read("balance").orElseThrow()
            + " (only committed data -> no dirty read)");
  }

  private static void nonRepeatableReadNarrative() {
    System.out.println("\n=== B. Non-repeatable read: a row's value changes mid-transaction ===");
    List.of(IsolationLevel.READ_COMMITTED, IsolationLevel.REPEATABLE_READ)
        .forEach(
            level -> {
              long[] reads = nonRepeatableScenario(level);
              String note =
                  reads[0] == reads[1]
                      ? "stable (REPEATABLE READ pins the snapshot)"
                      : "CHANGED under it (non-repeatable)";
              System.out.printf(
                  "  %-16s first read=%d, after another txn commits second read=%d -> %s%n",
                  level, reads[0], reads[1], note);
            });
  }

  private static void phantomReadNarrative() {
    System.out.println("\n=== C. Phantom read: a range query sees NEW rows mid-transaction ===");
    List.of(IsolationLevel.REPEATABLE_READ, IsolationLevel.SERIALIZABLE)
        .forEach(
            level -> {
              long[] counts = phantomScenario(level);
              String note =
                  counts[0] == counts[1]
                      ? "stable (SERIALIZABLE freezes the row set)"
                      : "GREW (a phantom row appeared)";
              System.out.printf(
                  "  %-16s count(balance>=500) before=%d, after an insert commits after=%d -> %s%n",
                  level, counts[0], counts[1], note);
            });
  }

  private static void anomalyLadder() {
    System.out.println("\n=== D. The ANSI isolation ladder (derived by running each scenario) ===");
    System.out.printf("  %-18s %-7s %-15s %-8s%n", "level", "dirty", "non-repeatable", "phantom");
    List.of(IsolationLevel.values())
        .forEach(
            level ->
                System.out.printf(
                    "  %-18s %-7s %-15s %-8s%n",
                    level,
                    yesNo(dirtyScenario(level)),
                    yesNo(anomaly(nonRepeatableScenario(level))),
                    yesNo(anomaly(phantomScenario(level)))));
    System.out.println(
        "  higher levels rule out more anomalies at the cost of concurrency (MVCC keeps reads non-blocking)");
  }

  private static boolean dirtyScenario(IsolationLevel readerLevel) {
    Database database = new Database();
    database.seed("balance", 100);
    Transaction writer = database.begin(IsolationLevel.READ_COMMITTED);
    writer.write("balance", 999);
    Transaction reader = database.begin(readerLevel);
    int seen = reader.read("balance").orElse(100);
    writer.rollback();
    return seen != 100;
  }

  private static long[] nonRepeatableScenario(IsolationLevel level) {
    Database database = new Database();
    database.seed("qty", 1);
    Transaction reader = database.begin(level);
    long first = reader.read("qty").orElseThrow();
    Transaction writer = database.begin(IsolationLevel.READ_COMMITTED);
    writer.write("qty", 0);
    writer.commit();
    long second = reader.read("qty").orElseThrow();
    return new long[] {first, second};
  }

  private static long[] phantomScenario(IsolationLevel level) {
    Database database = new Database();
    database.seed("acct:1", 500);
    database.seed("acct:2", 500);
    Transaction reader = database.begin(level);
    long before = reader.countMatching(value -> value >= 500);
    Transaction writer = database.begin(IsolationLevel.READ_COMMITTED);
    writer.write("acct:3", 500);
    writer.commit();
    long after = reader.countMatching(value -> value >= 500);
    return new long[] {before, after};
  }

  private static boolean anomaly(long[] reads) {
    return reads[0] != reads[1];
  }

  private static String yesNo(boolean value) {
    return value ? "yes" : "no";
  }
}
