package com.codivora.education.backend.kafka;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

final class Partition {
  private final int id;
  private final List<EventRecord> log = new ArrayList<>();

  Partition(int id) {
    this.id = id;
  }

  int id() {
    return id;
  }

  long append(String key, String value) {
    long offset = log.size();
    log.add(new EventRecord(offset, key, value));
    return offset;
  }

  long logEndOffset() {
    return log.size();
  }

  Stream<EventRecord> from(long offset) {
    return log.stream().filter(record -> record.offset() >= offset);
  }

  List<EventRecord> records() {
    return List.copyOf(log);
  }
}
