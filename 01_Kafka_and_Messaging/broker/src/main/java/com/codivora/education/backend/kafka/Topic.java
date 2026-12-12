package com.codivora.education.backend.kafka;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

final class Topic {
  private final String name;
  private final List<Partition> partitions;
  private final AtomicInteger roundRobin = new AtomicInteger();

  Topic(String name, int partitionCount) {
    this.name = name;
    this.partitions = IntStream.range(0, partitionCount).mapToObj(Partition::new).toList();
  }

  String name() {
    return name;
  }

  int partitionCount() {
    return partitions.size();
  }

  Partition partition(int id) {
    return partitions.get(id);
  }

  List<Partition> partitions() {
    return partitions;
  }

  int partitionForKey(String key) {
    return key == null
        ? roundRobin.getAndIncrement() % partitions.size()
        : Math.floorMod(key.hashCode(), partitions.size());
  }

  RecordMetadata publish(String key, String value) {
    int target = partitionForKey(key);
    long offset = partitions.get(target).append(key, value);
    return new RecordMetadata(target, offset);
  }
}
