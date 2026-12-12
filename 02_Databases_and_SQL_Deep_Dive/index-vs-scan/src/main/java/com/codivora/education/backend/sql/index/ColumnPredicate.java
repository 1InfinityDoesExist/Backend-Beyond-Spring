package com.codivora.education.backend.sql.index;

record ColumnPredicate(String column, boolean range) {
  static ColumnPredicate equals(String column) {
    return new ColumnPredicate(column, false);
  }

  static ColumnPredicate rangeOn(String column) {
    return new ColumnPredicate(column, true);
  }
}
