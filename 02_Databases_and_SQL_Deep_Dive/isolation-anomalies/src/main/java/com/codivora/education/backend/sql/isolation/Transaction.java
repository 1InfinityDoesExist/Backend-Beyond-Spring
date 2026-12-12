package com.codivora.education.backend.sql.isolation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntPredicate;

final class Transaction {
  private final int id;
  private final IsolationLevel level;
  private final Database database;
  private final Map<String, Integer> writes = new LinkedHashMap<>();
  private final Map<String, Integer> snapshot;
  private boolean open = true;

  Transaction(int id, IsolationLevel level, Database database, Map<String, Integer> snapshot) {
    this.id = id;
    this.level = level;
    this.database = database;
    this.snapshot = snapshot;
  }

  int id() {
    return id;
  }

  IsolationLevel level() {
    return level;
  }

  boolean open() {
    return open;
  }

  Map<String, Integer> writes() {
    return writes;
  }

  Map<String, Integer> snapshot() {
    return snapshot;
  }

  Optional<Integer> read(String key) {
    return database.read(this, key);
  }

  void write(String key, int value) {
    writes.put(key, value);
  }

  long countMatching(IntPredicate predicate) {
    return database.countMatching(this, predicate);
  }

  void commit() {
    database.commit(this);
    open = false;
  }

  void rollback() {
    database.rollback(this);
    open = false;
  }
}
