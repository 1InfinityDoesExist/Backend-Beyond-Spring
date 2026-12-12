# B+Tree index seek vs full table scan — core mechanism demo

A runnable `main()` over a 100 000-row in-memory table that shows **why an index turns a scan into a
seek**, counting the rows/pages each access reads. It mirrors the PDF's seek-vs-scan walkthrough,
composite/leftmost-prefix rules, covering indexes, and sargability.

## What each class does

- **`Person`** — one table row (`id`, `lastName`, `firstName`, `city`, `email`).
- **`Table`** — the heap: rows in insertion order. `fullScan(predicate)` reads **every** row (O(n)) —
  that is exactly the cost an unindexed `WHERE` pays.
- **`BTreeIndex<K>`** — a `TreeMap` standing in for a B+Tree (a sorted structure). `height()` computes
  the tree depth from the `fanout` (256), so a point lookup costs ~`height` page reads (O(log n)).
  `range(low, high)` uses the sorted sub-map — descend once, then slide the leaf chain; `leavesFor`
  estimates how many leaf pages a range touches.
- **`CompositeIndex`** / **`ColumnPredicate`** — model an index on ordered columns `(a, b, c)`.
  `usablePrefix` walks the columns left to right, counting how many the query can use and **stopping at
  the first range predicate** (range-stops-the-chain); a query that doesn't constrain the leading
  column gets prefix 0 (not left-anchored). `covers` reports whether the select-list is a subset of the
  index columns (index-only scan, no table lookup).
- **`IndexDemo`** — orchestrates the five sections.

## What the demo prints

1. **Point lookup** — full scan reads all 100 000 rows; the index seek reads ~3 B+Tree pages
   (~33 000× fewer) — with the write-amplification price called out.
2. **Range scan** — `BETWEEN` reads 100 000 rows by scan vs a handful of pages by descending once and
   sliding the sorted leaf chain.
3. **Composite leftmost-prefix** — `(a, b, c)` serves `a`, `a,b`, `a,b,c`; refuses `b` alone; and a
   range on `b` stops the index so `c` can't be used.
4. **Covering vs bookmark lookup** — `SELECT firstName WHERE lastName=?` is answered index-only (0
   table lookups); `SELECT city` on the same index needs one bookmark lookup per matched row.
5. **Sargability** — `WHERE LOWER(email)=?` wraps the column in a function and defeats the index (full
   scan); the bare-column form seeks.

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp index-vs-scan/target/classes \
  com.codivora.education.backend.sql.index.IndexDemo
```

## Trade-offs & edge cases (from the PDF)

- **Seek vs scan** is O(log n) vs O(n); an index is read-speed **bought with write cost + storage** —
  index what queries use, not every column.
- **Leftmost-prefix + range-stops-the-chain** decide whether a composite index is even usable.
- **Covering index** is the fastest read there is (the table is never touched).
- A **full scan is not always a bug** — when a predicate matches most rows the planner correctly reads
  the table straight through.
- **Non-sargable predicates** (functions, leading wildcards, type casts) silently disable indexes.
