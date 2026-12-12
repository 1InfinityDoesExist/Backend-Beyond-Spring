package com.codivora.education.backend.sql.isolation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntPredicate;

final class Database {
  private final Map<String, Integer> committed = new LinkedHashMap<>();
  private final List<Transaction> active = new ArrayList<>();
  private int nextTxnId = 1;

  void seed(String key, int value) {
    committed.put(key, value);
  }

  Transaction begin(IsolationLevel level) {
    Map<String, Integer> snapshot =
        level == IsolationLevel.REPEATABLE_READ || level == IsolationLevel.SERIALIZABLE
            ? new LinkedHashMap<>(committed)
            : Map.of();
    Transaction transaction = new Transaction(nextTxnId++, level, this, snapshot);
    active.add(transaction);
    return transaction;
  }

  Optional<Integer> read(Transaction reader, String key) {
    if (reader.writes().containsKey(key)) {
      return Optional.of(reader.writes().get(key));
    }
    return switch (reader.level()) {
      case READ_UNCOMMITTED -> Optional.ofNullable(dirtyOrCommitted(reader, key));
      case READ_COMMITTED -> Optional.ofNullable(committed.get(key));
      case REPEATABLE_READ, SERIALIZABLE -> Optional.ofNullable(reader.snapshot().get(key));
    };
  }

  long countMatching(Transaction reader, IntPredicate predicate) {
    Map<String, Integer> visible =
        switch (reader.level()) {
          case SERIALIZABLE -> reader.snapshot();
          case READ_UNCOMMITTED -> uncommittedView(reader);
          case READ_COMMITTED, REPEATABLE_READ -> committed;
        };
    return visible.values().stream().filter(predicate::test).count();
  }

  void commit(Transaction transaction) {
    committed.putAll(transaction.writes());
    active.remove(transaction);
  }

  void rollback(Transaction transaction) {
    active.remove(transaction);
  }

  private Integer dirtyOrCommitted(Transaction reader, String key) {
    return active.stream()
        .filter(other -> other != reader && other.open() && other.writes().containsKey(key))
        .map(other -> other.writes().get(key))
        .findFirst()
        .orElse(committed.get(key));
  }

  private Map<String, Integer> uncommittedView(Transaction reader) {
    Map<String, Integer> view = new LinkedHashMap<>(committed);
    active.stream()
        .filter(other -> other != reader && other.open())
        .forEach(other -> view.putAll(other.writes()));
    return view;
  }
}
