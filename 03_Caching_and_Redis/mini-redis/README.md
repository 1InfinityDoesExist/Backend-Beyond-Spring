# Mini Redis — data structures + TTL + eviction demo

A runnable `main()` that reimplements the core of an in-memory data-structure server: the five workhorse
types, TTL expiry (lazy + active), and `maxmemory` eviction (LRU vs LFU vs noeviction). It mirrors the
PDF's structure→use-case mapping and the eviction/expiry sections.

## What each class does

- **`RedisType`** — the type tag on every key: `STRING`, `HASH`, `LIST`, `SET`, `ZSET` (one keyspace,
  typed values; a command on the wrong type is a `WRONGTYPE` error).
- **`Entry`** — one stored value plus the metadata the engine needs: `expireAtTick` (TTL),
  `lastAccessTick` (for LRU) and `freq` (for LFU).
- **`ZSet`** — the sorted set built the way Redis builds it: a `HashMap` (member→score, O(1)) **paired**
  with a `TreeSet` ordered by score-desc (the skiplist stand-in, O(log n) range + rank). `revRange`
  returns the top-N without sorting at query time; `revRank` returns a member's 0-based rank from the
  top.
- **`MiniRedis`** — the single-threaded engine. A logical `clock` drives TTL and recency (`advanceClock`
  simulates time). Every read goes through `live` (lazy-expire + bump `lastAccessTick`/`freq`); every
  new key goes through `admitNewKey`, which enforces `maxKeys` by applying the eviction policy.
  Implements STRING (`setString`/`get`/`incr`), HASH (`hset`/`hget`/`hincrby`), LIST
  (`rpush`/`lpush`/`lpop`/`rpop`/`lrange`), SET (`sadd`/`sismember`/`sinter`), ZSET
  (`zadd`/`zrevrange`/`zrevrank`), plus `ttl` and `activeExpireCycle`.
- **`EvictionPolicy`** / **`WriteRejectedException`** — `NOEVICTION` (reject the write),
  `ALLKEYS_LRU`, `ALLKEYS_LFU`.
- **`RedisDemo`** — the seven-section trace.

## What the demo prints

1. **STRING** — cache a session value; `INCR` a counter three times (atomic on the single thread, no
   GET-then-SET race).
2. **HASH** — an object under one key; fields updated independently with `HINCRBY`.
3. **LIST** — a FIFO queue: `RPUSH` to enqueue, `LPOP` to consume oldest-first.
4. **SET** — membership test and `SINTER` for mutual friends.
5. **SORTED SET** — a leaderboard: `ZREVRANGE 0 2` for the top three, `ZREVRANK` for a member's rank.
6. **TTL & expiry** — a key lazily expires on access after the clock advances; an active sweep removes
   a batch of expired keys; a plain `SET` **clears the TTL** (the silent-immortal-key trap) while
   `SET ... KEEPTTL` preserves it.
7. **Eviction** — with the same access pattern, **LRU** evicts the hottest-but-idle key `A` (recency
   lies) while **LFU** keeps `A` and evicts the rarely-used `B`; a `noeviction` store rejects the write
   at capacity.

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp mini-redis/target/classes \
  com.codivora.education.backend.redis.RedisDemo
```

## Trade-offs & edge cases (from the PDF)

- **Single-threaded execution** makes every command atomic for free (the reason `INCR`/`ZADD` can't
  race) — the price is that one O(n) command stalls everyone.
- **Pick the type by the shape of the data**; Redis picks the encoding (listpack→hashtable,
  intset→hashtable, skiplist) automatically.
- **Expiry is lazy + active**, so a logically-dead key can linger in RAM briefly; and a plain `SET`
  wipes an existing TTL unless `KEEPTTL` is used.
- **Always set `maxmemory` + a policy** — `allkeys-lru`/`allkeys-lfu` for a cache, `noeviction` for a
  store; real LRU/LFU are **approximate** (sampled) to avoid a single-thread-stalling global scan.
