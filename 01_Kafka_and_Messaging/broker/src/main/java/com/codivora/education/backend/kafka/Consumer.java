package com.codivora.education.backend.kafka;

import java.util.List;

final class Consumer {
  private final String group;
  private final Topic topic;
  private final OffsetStore offsets;
  private final List<Integer> assigned;

  Consumer(String group, Topic topic, OffsetStore offsets, List<Integer> assigned) {
    this.group = group;
    this.topic = topic;
    this.offsets = offsets;
    this.assigned = List.copyOf(assigned);
  }

  List<PartitionRecord> poll() {
    return assigned.stream()
        .flatMap(
            partition ->
                topic
                    .partition(partition)
                    .from(offsets.committed(group, partition))
                    .map(record -> new PartitionRecord(partition, record)))
        .toList();
  }

  void commit(int partition, long offset) {
    offsets.commit(group, partition, offset);
  }
}
