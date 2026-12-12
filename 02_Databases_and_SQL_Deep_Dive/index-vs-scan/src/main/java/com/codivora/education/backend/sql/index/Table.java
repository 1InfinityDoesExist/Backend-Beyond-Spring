package com.codivora.education.backend.sql.index;

import java.util.List;
import java.util.function.Predicate;

final class Table {
  private final List<Person> rows;

  Table(List<Person> rows) {
    this.rows = List.copyOf(rows);
  }

  int size() {
    return rows.size();
  }

  List<Person> fullScan(Predicate<Person> predicate) {
    return rows.stream().filter(predicate).toList();
  }

  Person get(int rowId) {
    return rows.get(rowId);
  }
}
