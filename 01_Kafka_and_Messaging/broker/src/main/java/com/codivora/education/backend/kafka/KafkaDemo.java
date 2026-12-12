package com.codivora.education.backend.kafka;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public final class KafkaDemo {
  private KafkaDemo() {}

  public static void main(String[] args) {
    Topic orders = partitionsAndKeys();
    consumerGroups(orders);
    offsetCommitDiscipline();
    replay();
    consumerLag();
  }

  private static Topic partitionsAndKeys() {
    System.out.println(
        "=== A. Partitions + keyed partitioning: same key -> same partition -> per-key order ===");
    Topic orders = new Topic("orders", 3);
    List<String[]> events =
        List.of(
            new String[] {"order-42", "created"},
            new String[] {"order-7", "created"},
            new String[] {"order-42", "paid"},
            new String[] {"order-7", "shipped"},
            new String[] {"order-42", "shipped"},
            new String[] {"order-99", "created"});
    events.forEach(
        event -> {
          RecordMetadata meta = orders.publish(event[0], event[1]);
          System.out.printf(
              "  publish key=%-9s value=%-8s -> partition %d, offset %d%n",
              event[0], event[1], meta.partition(), meta.offset());
        });
    orders
        .partitions()
        .forEach(
            partition ->
                System.out.println(
                    "  partition "
                        + partition.id()
                        + " log: "
                        + partition.records().stream()
                            .map(record -> record.key() + "=" + record.value())
                            .toList()));
    System.out.println(
        "  order-42's three events share one partition -> their order is preserved end to end");
    System.out.println("  keyless events (null key) round-robin across partitions, NO ordering:");
    IntStream.rangeClosed(1, 4)
        .forEach(
            i -> {
              RecordMetadata meta = orders.publish(null, "metric-" + i);
              System.out.println("    metric-" + i + " -> partition " + meta.partition());
            });
    System.out.println(
        "  edge case: partition count is fixed up-front; adding partitions later breaks hash(key)%N");
    return orders;
  }

  private static void consumerGroups(Topic topic) {
    System.out.println("\n=== B. Consumer groups: queue within a group, pub-sub across groups ===");
    int partitions = topic.partitionCount();
    Map<Integer, List<Integer>> billing = assign(partitions, 2);
    System.out.println(
        "  group 'billing' (2 consumers / "
            + partitions
            + " partitions): "
            + formatAssignment(billing, 2)
            + " -> each partition read by exactly ONE member");
    Map<Integer, List<Integer>> reports = assign(partitions, 4);
    long idle = 4 - reports.keySet().size();
    System.out.println(
        "  group 'reports' (4 consumers / "
            + partitions
            + " partitions): "
            + formatAssignment(reports, 4)
            + " -> "
            + idle
            + " consumer(s) IDLE (partitions cap parallelism)");
    long total = topic.partitions().stream().mapToLong(Partition::logEndOffset).sum();
    System.out.println(
        "  different groups keep independent bookmarks -> 'billing' and 'analytics' each read all "
            + total
            + " records (pub-sub)");
  }

  private static void offsetCommitDiscipline() {
    System.out.println(
        "\n=== C. Offset-commit discipline: at-least-once vs at-most-once (the crash drill) ===");
    Topic payments = new Topic("payments", 1);
    IntStream.rangeClosed(0, 4).forEach(i -> payments.publish("acct-9", "pay-" + i));
    long logEnd = payments.partition(0).logEndOffset();

    OffsetStore atLeastOnce = new OffsetStore();
    Consumer settlement = new Consumer("settlement", payments, atLeastOnce, List.of(0));
    List<PartitionRecord> firstPoll = settlement.poll();
    Set<Long> idempotentSink = new LinkedHashSet<>();
    List<Long> naiveSink = new ArrayList<>();
    firstPoll.stream()
        .limit(3)
        .forEach(
            record -> {
              naiveSink.add(record.record().offset());
              idempotentSink.add(record.record().offset());
            });
    System.out.println(
        "  at-least-once: processed offsets "
            + naiveSink
            + " then CRASH before commit (committed still "
            + atLeastOnce.committed("settlement", 0)
            + ")");
    settlement
        .poll()
        .forEach(
            record -> {
              naiveSink.add(record.record().offset());
              idempotentSink.add(record.record().offset());
            });
    settlement.commit(0, logEnd);
    System.out.println(
        "  restart re-polls from committed=0 -> naive sink applied "
            + naiveSink
            + " (0,1,2 DUPLICATED)");
    System.out.println(
        "  idempotent consumer (dedup by offset) applied each once -> " + idempotentSink);

    OffsetStore atMostOnce = new OffsetStore();
    Consumer audit = new Consumer("audit", payments, atMostOnce, List.of(0));
    List<PartitionRecord> poll = audit.poll();
    audit.commit(0, logEnd);
    List<Long> applied = poll.stream().limit(3).map(record -> record.record().offset()).toList();
    System.out.println(
        "  at-most-once: auto-commit ticked to "
            + atMostOnce.committed("audit", 0)
            + " BEFORE processing; crash after offsets "
            + applied);
    System.out.println(
        "  re-poll from committed="
            + logEnd
            + " -> "
            + audit.poll().size()
            + " records; offsets [3, 4] SKIPPED = SILENT LOSS");
  }

  private static void replay() {
    System.out.println(
        "\n=== D. Replay: reset the bookmark, reprocess history (nothing is deleted on read) ===");
    Topic clicks = new Topic("clicks", 1);
    IntStream.rangeClosed(1, 6).forEach(i -> clicks.publish("u-1", "click-" + i));
    OffsetStore offsets = new OffsetStore();
    Consumer etl = new Consumer("etl", clicks, offsets, List.of(0));
    int firstPass = etl.poll().size();
    etl.commit(0, clicks.partition(0).logEndOffset());
    System.out.println(
        "  first pass consumed "
            + firstPass
            + " records, committed offset="
            + offsets.committed("etl", 0));
    offsets.commit("etl", 0, 0);
    System.out.println(
        "  reset committed->0 and re-poll -> replayed "
            + etl.poll().size()
            + " records from the start");
    System.out.println("  replay reaches only as far back as retention keeps the segments");
  }

  private static void consumerLag() {
    System.out.println(
        "\n=== E. Consumer lag = log-end-offset - committed (the saturation gauge) ===");
    Topic telemetry = new Topic("telemetry", 2);
    IntStream.rangeClosed(1, 10).forEach(i -> telemetry.publish("dev-" + (i % 3), "sample-" + i));
    OffsetStore offsets = new OffsetStore();
    String group = "aggregator";
    System.out.println(
        "  produced 10 records; lag before consuming = " + lag(telemetry, offsets, group));
    telemetry.partitions().forEach(p -> offsets.commit(group, p.id(), p.logEndOffset() / 2));
    System.out.println(
        "  consumed roughly half -> lag = "
            + lag(telemetry, offsets, group)
            + " (growing lag => add consumers up to partition count, then make each record cheaper)");
    telemetry.partitions().forEach(p -> offsets.commit(group, p.id(), p.logEndOffset()));
    System.out.println("  caught up -> lag = " + lag(telemetry, offsets, group));
  }

  private static Map<Integer, List<Integer>> assign(int partitions, int members) {
    return IntStream.range(0, partitions).boxed().collect(Collectors.groupingBy(p -> p % members));
  }

  private static String formatAssignment(Map<Integer, List<Integer>> assignment, int members) {
    return IntStream.range(0, members)
        .mapToObj(member -> "c" + member + "=" + assignment.getOrDefault(member, List.of()))
        .collect(Collectors.joining(", "));
  }

  private static long lag(Topic topic, OffsetStore offsets, String group) {
    return topic.partitions().stream()
        .mapToLong(partition -> partition.logEndOffset() - offsets.committed(group, partition.id()))
        .sum();
  }
}
