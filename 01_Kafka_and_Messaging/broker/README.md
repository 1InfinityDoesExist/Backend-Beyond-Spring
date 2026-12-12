# In-memory Kafka broker — core mechanism demo

A runnable, single-`main()` trace of the Kafka essentials interviewers probe: **partitions** (ordering
+ parallelism), **keyed partitioning** (`hash(key) % partitions`), **consumer groups + offset commit**,
**at-least-once vs at-most-once** (the crash drill), **replay**, and **consumer lag** — all over a tiny
in-memory append-only log. No Kafka cluster required.

## What each class does

- **`EventRecord`** — one stored record: an immutable per-partition `offset` plus `key`/`value`. The
  offset is the record's permanent address (0, 1, 2, … never reused within a partition).
- **`Partition`** — an append-only log (`ArrayList`). `append` assigns the next offset (the
  log-end-offset), `from(offset)` streams records forward from a position — the only ordering
  guarantee Kafka gives is *offset order within one partition*.
- **`Topic`** — a name plus N `Partition`s. `partitionForKey` routes a keyed record with
  `Math.floorMod(key.hashCode(), N)` so the **same key always lands on the same partition** (per-key
  order); a **null key round-robins** (no ordering). `publish` returns `RecordMetadata(partition,
  offset)`.
- **`OffsetStore`** — the `__consumer_offsets` analog: a `Map<(group, partition) -> committed offset>`.
  Each group keeps its **own** bookmark, which is what makes different groups independent.
- **`Consumer`** — bound to a group and a set of assigned partitions. `poll` reads each assigned
  partition **from its committed offset** onward; `commit` advances the bookmark. Whether you commit
  before or after processing is what sets your delivery guarantee.
- **`KafkaDemo`** — orchestrates the five demonstrations below.

## What the demo prints

1. **Partitions + keyed partitioning** — `order-42`'s three events all land on one partition (order
   preserved); a different key lands elsewhere; null-key events round-robin. Notes the edge case that
   partition count is fixed up-front (adding partitions breaks the `hash(key) % N` mapping).
2. **Consumer groups** — within a group each partition is read by exactly one member (queue
   semantics); with more consumers than partitions the extras sit **idle**; different groups each read
   the whole topic (pub-sub).
3. **Offset-commit discipline (the crash drill)** — *at-least-once* commits **after** processing, so a
   crash re-polls from the last commit and **reprocesses** (duplicates) unless the consumer is
   idempotent (here dedup by offset). *At-most-once* commits **before** processing (the auto-commit
   trap), so a crash **skips** unprocessed records = silent loss.
4. **Replay** — reset the committed offset back to 0 and re-poll to reprocess history; nothing is
   deleted on read (retention, not consumption, bounds how far back you can replay).
5. **Consumer lag** — `lag = log-end-offset − committed`, summed over partitions; growing lag is the
   signal to add consumers (up to the partition count) and then make each record cheaper.

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp broker/target/classes \
  com.codivora.education.backend.kafka.KafkaDemo
```

The program prints its trace and exits.

## Trade-offs & edge cases covered (from the PDF)

- **Partition = ordering + parallelism unit**: per-key order only, global order needs one partition
  (no parallelism), hot keys skew partitions, partition count is a decision you make early.
- **Commit timing IS the guarantee**: commit-after-process = at-least-once + idempotency (the honest
  industry default); commit-before-process / auto-commit = at-most-once = silent loss.
- **Groups**: queue within a group, pub-sub across groups; consumers beyond partition count idle.
- **Replay**: a bookmark move, bounded by retention — "we can always reprocess" is only true inside
  the retention window.
- **Lag** is the saturation gauge; watch it per partition to tell "add consumers" from "fix skew".
