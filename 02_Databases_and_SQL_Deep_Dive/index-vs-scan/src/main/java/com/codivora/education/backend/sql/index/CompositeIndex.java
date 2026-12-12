package com.codivora.education.backend.sql.index;

import java.util.List;

final class CompositeIndex {
  private final List<String> columns;

  CompositeIndex(List<String> columns) {
    this.columns = List.copyOf(columns);
  }

  List<String> columns() {
    return columns;
  }

  int usablePrefix(List<ColumnPredicate> query) {
    int used = 0;
    for (String column : columns) {
      ColumnPredicate predicate =
          query.stream().filter(p -> p.column().equals(column)).findFirst().orElse(null);
      if (predicate == null) {
        break;
      }
      used++;
      if (predicate.range()) {
        break;
      }
    }
    return used;
  }

  boolean covers(List<String> selectColumns, List<ColumnPredicate> query) {
    return usablePrefix(query) > 0 && columns.containsAll(selectColumns);
  }
}
