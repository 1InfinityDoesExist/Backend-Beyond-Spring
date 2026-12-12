package com.codivora.education.backend.sql.index;

import java.util.List;
import java.util.stream.IntStream;

public final class IndexDemo {
  private static final int ROWS = 100_000;
  private static final int FANOUT = 256;
  private static final List<String> LAST_NAMES =
      List.of("Smith", "Jones", "Brown", "Taylor", "Wilson");
  private static final List<String> FIRST_NAMES =
      List.of("John", "Mary", "David", "Sarah", "James");
  private static final List<String> CITIES = List.of("London", "Paris", "Berlin", "Madrid");

  private IndexDemo() {}

  public static void main(String[] args) {
    Table table = buildTable();
    BTreeIndex<String> emailIndex = new BTreeIndex<>(FANOUT);
    BTreeIndex<Integer> idIndex = new BTreeIndex<>(FANOUT);
    IntStream.range(0, ROWS)
        .forEach(
            id -> {
              Person person = table.get(id);
              emailIndex.insert(person.email(), id);
              idIndex.insert(person.id(), id);
            });

    seekVsScan(table, emailIndex);
    rangeScan(table, idIndex);
    leftmostPrefix();
    coveringVsBookmark(table);
    sargability(table, emailIndex);
  }

  private static Table buildTable() {
    List<Person> people =
        IntStream.range(0, ROWS)
            .mapToObj(
                id ->
                    new Person(
                        id,
                        LAST_NAMES.get(id % LAST_NAMES.size()),
                        FIRST_NAMES.get((id / LAST_NAMES.size()) % FIRST_NAMES.size()),
                        CITIES.get(id % CITIES.size()),
                        "user-" + id + "@mail.com"))
            .toList();
    return new Table(people);
  }

  private static void seekVsScan(Table table, BTreeIndex<String> emailIndex) {
    System.out.println(
        "=== A. Point lookup: full table scan vs B+Tree index seek (rows/pages read) ===");
    String target = "user-73421@mail.com";
    int scanned = table.size();
    List<Person> byScan = table.fullScan(person -> person.email().equals(target));
    System.out.printf(
        "  full scan  WHERE email='%s' -> matched %d, READ %d rows (O(n))%n",
        target, byScan.size(), scanned);
    List<Integer> bySeek = emailIndex.seek(target);
    int pages = emailIndex.height();
    System.out.printf(
        "  index seek WHERE email='%s' -> matched %d, READ %d B+Tree pages (O(log n)) [~%dx fewer]%n",
        target, bySeek.size(), pages, scanned / pages);
    System.out.println(
        "  the price: every INSERT/UPDATE/DELETE must maintain the index (write amplification)");
  }

  private static void rangeScan(Table table, BTreeIndex<Integer> idIndex) {
    System.out.println("\n=== B. Range scan: leaf-chain slide vs full scan ===");
    int low = 50_000;
    int high = 50_010;
    int scanned = table.size();
    List<Person> byScan = table.fullScan(person -> person.id() >= low && person.id() <= high);
    List<Integer> byRange = idIndex.range(low, high);
    int pages = idIndex.height() + idIndex.leavesFor(byRange.size());
    System.out.printf(
        "  full scan  WHERE id BETWEEN %d AND %d -> matched %d, READ %d rows%n",
        low, high, byScan.size(), scanned);
    System.out.printf(
        "  index range same predicate            -> matched %d, READ %d pages"
            + " (descend once, then slide the sorted leaf chain)%n",
        byRange.size(), pages);
  }

  private static void leftmostPrefix() {
    System.out.println(
        "\n=== C. Composite index (a, b, c): leftmost-prefix + range-stops-the-chain ===");
    CompositeIndex index = new CompositeIndex(List.of("a", "b", "c"));
    List<List<ColumnPredicate>> queries =
        List.of(
            List.of(ColumnPredicate.equals("a")),
            List.of(ColumnPredicate.equals("a"), ColumnPredicate.equals("b")),
            List.of(
                ColumnPredicate.equals("a"),
                ColumnPredicate.equals("b"),
                ColumnPredicate.equals("c")),
            List.of(ColumnPredicate.equals("b")),
            List.of(
                ColumnPredicate.equals("a"),
                ColumnPredicate.rangeOn("b"),
                ColumnPredicate.equals("c")));
    queries.forEach(
        query -> {
          int prefix = index.usablePrefix(query);
          String verdict =
              prefix == 0
                  ? "NOT used (not left-anchored) -> full scan"
                  : "uses index, prefix length " + prefix;
          System.out.printf("  WHERE %-24s -> %s%n", describe(query), verdict);
        });
    System.out.println(
        "  a range on a column stops the index at that column (c after b>? is unusable)");
  }

  private static void coveringVsBookmark(Table table) {
    System.out.println("\n=== D. Covering (index-only) vs secondary index + bookmark lookup ===");
    CompositeIndex index = new CompositeIndex(List.of("lastName", "firstName"));
    long matched = table.fullScan(person -> person.lastName().equals("Smith")).size();
    boolean covering =
        index.covers(List.of("firstName"), List.of(ColumnPredicate.equals("lastName")));
    System.out.printf(
        "  SELECT firstName WHERE lastName='Smith' on index(lastName,firstName) -> %s, %d table lookups%n",
        covering ? "COVERING (index-only scan)" : "needs the table", covering ? 0 : matched);
    boolean covering2 = index.covers(List.of("city"), List.of(ColumnPredicate.equals("lastName")));
    System.out.printf(
        "  SELECT city      WHERE lastName='Smith' on index(lastName,firstName) -> %s, %d bookmark lookups%n",
        covering2 ? "COVERING" : "NOT covering", covering2 ? 0 : matched);
  }

  private static void sargability(Table table, BTreeIndex<String> emailIndex) {
    System.out.println("\n=== E. Sargability: a function on the column defeats the index ===");
    String target = "user-42@mail.com";
    int scanned = table.size();
    System.out.printf(
        "  WHERE LOWER(email)='%s' -> function on column, index UNUSABLE -> full scan reads %d rows%n",
        target, scanned);
    System.out.printf(
        "  WHERE email='%s'        -> sargable (bare column) -> index seek reads %d pages%n",
        target, emailIndex.height());
    System.out.println(
        "  fix a non-sargable predicate by keeping the indexed column bare, or add an expression index");
  }

  private static String describe(List<ColumnPredicate> query) {
    return query.stream()
        .map(p -> p.column() + (p.range() ? ">?" : "=?"))
        .reduce((a, b) -> a + " AND " + b)
        .orElse("");
  }
}
