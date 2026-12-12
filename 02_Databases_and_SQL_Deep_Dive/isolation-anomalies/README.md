# Transaction isolation anomalies (MVCC) — core mechanism demo

A runnable `main()` that reproduces the three classic read anomalies — **dirty read**,
**non-repeatable read**, **phantom read** — and derives the ANSI isolation table by running each
scenario at every level. It models MVCC the way the PDF describes: writers create new versions, readers
see a point-in-time snapshot, so readers never block writers.

## What each class does

- **`IsolationLevel`** — the ladder: `READ_UNCOMMITTED` → `READ_COMMITTED` → `REPEATABLE_READ` →
  `SERIALIZABLE`.
- **`Database`** — the MVCC engine. `committed` is the latest committed state; each active
  `Transaction` holds its own uncommitted `writes`. `begin(level)` captures a **snapshot** (a copy of
  committed state) for `REPEATABLE_READ`/`SERIALIZABLE`. The read rules encode the whole ladder:
  - `READ_UNCOMMITTED` — may return another active transaction's uncommitted write (**dirty**).
  - `READ_COMMITTED` — always reads the latest committed value (so a re-read can change).
  - `REPEATABLE_READ`/`SERIALIZABLE` — read the pinned snapshot value (re-reads are stable).
  - `countMatching` (a range/predicate query) reads **live committed rows** for `READ_COMMITTED` and
    `REPEATABLE_READ` (a newly committed row appears = **phantom**) but the frozen snapshot for
    `SERIALIZABLE` (no phantom).
- **`Transaction`** — `read`, `write`, `countMatching`, `commit`, `rollback`, delegating to the engine
  with its own isolation level and snapshot.
- **`IsolationDemo`** — three narrated scenarios plus the derived ladder table.

## What the demo prints

1. **Dirty read** — a `READ UNCOMMITTED` reader sees a writer's `999`, the writer rolls back, and that
   value never existed; a `READ COMMITTED` reader only ever sees committed data.
2. **Non-repeatable read** — under `READ COMMITTED` a row's value changes between two reads in the same
   transaction; under `REPEATABLE READ` the snapshot pins it.
3. **Phantom read** — a `count(balance>=500)` grows under `REPEATABLE READ` when another transaction
   inserts a matching row; under `SERIALIZABLE` the row set is frozen.
4. **The ANSI ladder** — a table built from the observations, matching the textbook result exactly:

   | level | dirty | non-repeatable | phantom |
   |---|---|---|---|
   | READ UNCOMMITTED | yes | yes | yes |
   | READ COMMITTED | no | yes | yes |
   | REPEATABLE READ | no | no | yes |
   | SERIALIZABLE | no | no | no |

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp isolation-anomalies/target/classes \
  com.codivora.education.backend.sql.isolation.IsolationDemo
```

## Trade-offs & edge cases (from the PDF)

- Each level up the ladder rules out one more anomaly at the cost of concurrency — `READ COMMITTED` is
  usually right; escalate to `SERIALIZABLE` only for invariants that need it.
- **MVCC** is why readers don't block writers: a write makes a new version, reads see a snapshot.
- A specific hot row that must be serialized is better handled with an explicit lock
  (`SELECT ... FOR UPDATE`) than by raising the whole transaction's isolation level.
