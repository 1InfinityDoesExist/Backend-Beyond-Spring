package com.codivora.education.backend.redis;

public final class RedisDemo {
  private RedisDemo() {}

  public static void main(String[] args) {
    MiniRedis redis = new MiniRedis(1_000, EvictionPolicy.ALLKEYS_LRU);
    strings(redis);
    hashes(redis);
    lists(redis);
    sets(redis);
    sortedSets(redis);
    ttlExpiry();
    eviction();
  }

  private static void strings(MiniRedis redis) {
    System.out.println(
        "=== A. STRING: cache value + atomic counter (INCR is atomic on the single thread) ===");
    redis.setString("session:42", "alice", null, false);
    System.out.println(
        "  SET session:42 alice ; GET -> " + redis.get("session:42").orElse("(nil)"));
    redis.incr("views:home");
    redis.incr("views:home");
    long views = redis.incr("views:home");
    System.out.println(
        "  INCR views:home x3 -> " + views + " (no GET-then-SET race: one command, atomic)");
  }

  private static void hashes(MiniRedis redis) {
    System.out.println("\n=== B. HASH: an object under one key (HSET/HGET/HINCRBY) ===");
    redis.hset("user:42", "name", "Alice");
    redis.hset("user:42", "city", "London");
    redis.hincrby("user:42", "logins", 1);
    redis.hincrby("user:42", "logins", 1);
    System.out.println(
        "  user:42 name="
            + redis.hget("user:42", "name").orElse("(nil)")
            + " logins="
            + redis.hget("user:42", "logins").orElse("0")
            + " (fields updated independently, no full-object rewrite)");
  }

  private static void lists(MiniRedis redis) {
    System.out.println("\n=== C. LIST: a FIFO queue (RPUSH to enqueue, LPOP/BLPOP to consume) ===");
    redis.rpush("jobs", "email-1");
    redis.rpush("jobs", "email-2");
    redis.rpush("jobs", "email-3");
    System.out.println("  queue jobs -> " + redis.lrange("jobs"));
    System.out.println(
        "  worker LPOP -> "
            + redis.lpop("jobs").orElse("(nil)")
            + " (oldest first), remaining "
            + redis.lrange("jobs"));
  }

  private static void sets(MiniRedis redis) {
    System.out.println("\n=== D. SET: dedup membership + intersection (SADD/SISMEMBER/SINTER) ===");
    redis.sadd("friends:alice", "bob");
    redis.sadd("friends:alice", "carol");
    redis.sadd("friends:alice", "dave");
    redis.sadd("friends:bob", "carol");
    redis.sadd("friends:bob", "dave");
    redis.sadd("friends:bob", "erin");
    System.out.println("  is bob a friend of alice? " + redis.sismember("friends:alice", "bob"));
    System.out.println(
        "  mutual friends (SINTER) -> " + redis.sinter("friends:alice", "friends:bob"));
  }

  private static void sortedSets(MiniRedis redis) {
    System.out.println(
        "\n=== E. SORTED SET: leaderboard (skiplist for order + hashtable for score) ===");
    redis.zadd("board", "alice", 50);
    redis.zadd("board", "bob", 90);
    redis.zadd("board", "carol", 70);
    redis.zadd("board", "dave", 90);
    System.out.println("  ZREVRANGE 0 2 (top 3) -> " + redis.zrevrange("board", 0, 2));
    System.out.println(
        "  ZREVRANK carol -> "
            + redis.zrevrank("board", "carol")
            + " (0-based rank from the top; O(log n) via the skiplist, no query-time sort)");
  }

  private static void ttlExpiry() {
    System.out.println(
        "\n=== F. TTL & expiry: lazy on access + active sweep; SET clears TTL (the trap) ===");
    MiniRedis redis = new MiniRedis(1_000, EvictionPolicy.ALLKEYS_LRU);
    redis.setString("session:1", "alice", 10L, false);
    System.out.println(
        "  SET session:1 EX 10 ; TTL="
            + redis.ttl("session:1")
            + " ; GET -> "
            + redis.get("session:1").orElse("(nil)"));
    redis.advanceClock(11);
    System.out.println(
        "  clock +11 ; GET session:1 -> "
            + redis.get("session:1").orElse("(nil)")
            + " (lazily expired on access)");

    redis.setString("otp:1", "111", 5L, false);
    redis.setString("otp:2", "222", 5L, false);
    redis.advanceClock(6);
    System.out.println(
        "  two OTP keys past TTL ; active expire cycle removed "
            + redis.activeExpireCycle()
            + " keys (background ~10Hz sweep)");

    redis.setString("k", "v1", 10L, false);
    redis.setString("k", "v2", null, false);
    redis.advanceClock(20);
    System.out.println(
        "  SET k v1 EX 10, then plain SET k v2 -> TTL CLEARED ; after +20 GET k -> "
            + redis.get("k").orElse("(nil)")
            + " (silent immortal key!)");
    redis.setString("k2", "v1", 10L, false);
    redis.setString("k2", "v2", null, true);
    redis.advanceClock(20);
    System.out.println(
        "  SET k2 v1 EX 10, then SET k2 v2 KEEPTTL -> after +20 GET k2 -> "
            + redis.get("k2").orElse("(nil)")
            + " (TTL preserved)");
  }

  private static void eviction() {
    System.out.println(
        "\n=== G. Eviction at maxmemory: LRU vs LFU pick different victims (recency can lie) ===");
    System.out.println(
        "  LRU victim = "
            + runAccessPattern(EvictionPolicy.ALLKEYS_LRU)
            + " (least-recently-used: A was idle longest, even though it is the HOTTEST key)");
    System.out.println(
        "  LFU victim = "
            + runAccessPattern(EvictionPolicy.ALLKEYS_LFU)
            + " (least-frequently-used: keeps hot A, drops the rarely-used B)");
    System.out.println(
        "  note: real Redis SAMPLES a few keys (approximate) to avoid stalling the single thread");

    MiniRedis store = new MiniRedis(2, EvictionPolicy.NOEVICTION);
    store.setString("a", "1", null, false);
    store.setString("b", "2", null, false);
    try {
      store.setString("c", "3", null, false);
    } catch (WriteRejectedException rejected) {
      System.out.println(
          "  noeviction store at capacity -> "
              + rejected.getMessage()
              + " (safe for a store, OOM-risk if unbounded)");
    }
  }

  private static String runAccessPattern(EvictionPolicy policy) {
    MiniRedis cache = new MiniRedis(3, policy);
    cache.setString("A", "1", null, false);
    cache.setString("B", "1", null, false);
    cache.setString("C", "1", null, false);
    cache.advanceClock(1);
    cache.get("A");
    cache.advanceClock(1);
    cache.get("A");
    cache.advanceClock(1);
    cache.get("A");
    cache.advanceClock(1);
    cache.get("B");
    cache.advanceClock(1);
    cache.get("C");
    cache.setString("D", "1", null, false);
    return cache.lastEvicted();
  }
}
