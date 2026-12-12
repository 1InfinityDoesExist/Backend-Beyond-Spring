# Databases & SQL Deep Dive — Spring Boot examples

Runnable demos of the two core mechanisms behind "Databases & SQL Deep Dive".

- **`index-vs-scan/`** — a plain-Java `main()` over a 100 000-row table that counts the rows/pages read
  by a full table scan (O(n)) versus a B+Tree index seek (O(log n)), plus composite leftmost-prefix +
  range-stops-the-chain, covering (index-only) scans, and sargability.
- **`isolation-anomalies/`** — a plain-Java `main()` MVCC simulator that reproduces dirty, non-repeatable,
  and phantom reads and derives the ANSI isolation table (READ UNCOMMITTED → SERIALIZABLE) by running
  each scenario at every level.

## Build & run

```bash
mvn -q -o compile
java -cp index-vs-scan/target/classes \
  com.codivora.education.backend.sql.index.IndexDemo
java -cp isolation-anomalies/target/classes \
  com.codivora.education.backend.sql.isolation.IsolationDemo
```

Aggregator POM: `packaging=pom`, parent `spring-boot-starter-parent:3.5.16`, Java 21, groupId
`com.codivora.education`.
