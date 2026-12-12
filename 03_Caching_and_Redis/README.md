# Caching & Redis — Spring Boot examples

Runnable demo of the core mechanism behind "Caching & Redis".

- **`mini-redis/`** — a plain-Java `main()` that reimplements an in-memory data-structure server: the
  five workhorse types (string, hash, list, set, sorted set with the skiplist+hashtable leaderboard),
  TTL expiry (lazy on access + active sweep, plus the SET-clears-TTL trap), and `maxmemory` eviction
  showing LRU vs LFU picking different victims (recency can lie) and `noeviction` rejecting writes.

## Build & run

```bash
mvn -q -o compile
java -cp mini-redis/target/classes \
  com.codivora.education.backend.redis.RedisDemo
```

Aggregator POM: `packaging=pom`, parent `spring-boot-starter-parent:3.5.16`, Java 21, groupId
`com.codivora.education`.
