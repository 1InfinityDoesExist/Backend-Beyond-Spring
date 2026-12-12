package com.codivora.education.backend.kafka;

import java.util.HashMap;
import java.util.Map;

final class OffsetStore {
  private record Key(String group, int partition) {}

  private final Map<Key, Long> committed = new HashMap<>();

  void commit(String group, int partition, long offset) {
    committed.put(new Key(group, partition), offset);
  }

  long committed(String group, int partition) {
    return committed.getOrDefault(new Key(group, partition), 0L);
  }
}
