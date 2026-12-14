package com.codivora.education.backend.sql.isolation;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.IntPredicate;

final class Database {
  private final Map<String, Integer> committed = new LinkedHashMap<>();
  private final List<Transaction> active = new ArrayList<>();
  private int nextTxnId = 1;
  private final Map<IsolationLevel, BiFunction<Transaction, String, Optional<Integer>>> readers =
      readers();
  private final Map<IsolationLevel, Function<Transaction, Map<String, Integer>>> visibleViews =
      visibleViews();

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
    return readers.get(reader.level()).apply(reader, key);
  }

  long countMatching(Transaction reader, IntPredicate predicate) {
    Map<String, Integer> visible = visibleViews.get(reader.level()).apply(reader);
    return visible.values().stream().filter(predicate::test).count();
  }

  void commit(Transaction transaction) {
    committed.putAll(transaction.writes());
    active.remove(transaction);
  }

  void rollback(Transaction transaction) {
    active.remove(transaction);
  }

  private Map<IsolationLevel, BiFunction<Transaction, String, Optional<Integer>>> readers() {
    Map<IsolationLevel, BiFunction<Transaction, String, Optional<Integer>>> byLevel =
        new EnumMap<>(IsolationLevel.class);
    byLevel.put(
        IsolationLevel.READ_UNCOMMITTED,
        (reader, key) -> Optional.ofNullable(dirtyOrCommitted(reader, key)));
    byLevel.put(
        IsolationLevel.READ_COMMITTED, (reader, key) -> Optional.ofNullable(committed.get(key)));
    byLevel.put(
        IsolationLevel.REPEATABLE_READ,
        (reader, key) -> Optional.ofNullable(reader.snapshot().get(key)));
    byLevel.put(IsolationLevel.SERIALIZABLE, byLevel.get(IsolationLevel.REPEATABLE_READ));
    return byLevel;
  }

  private Map<IsolationLevel, Function<Transaction, Map<String, Integer>>> visibleViews() {
    Map<IsolationLevel, Function<Transaction, Map<String, Integer>>> byLevel =
        new EnumMap<>(IsolationLevel.class);
    byLevel.put(IsolationLevel.SERIALIZABLE, Transaction::snapshot);
    byLevel.put(IsolationLevel.READ_UNCOMMITTED, this::uncommittedView);
    byLevel.put(IsolationLevel.READ_COMMITTED, reader -> committed);
    byLevel.put(IsolationLevel.REPEATABLE_READ, reader -> committed);
    return byLevel;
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
