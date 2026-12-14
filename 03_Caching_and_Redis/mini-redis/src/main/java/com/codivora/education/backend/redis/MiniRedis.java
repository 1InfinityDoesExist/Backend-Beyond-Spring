package com.codivora.education.backend.redis;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

final class MiniRedis {
  private static final Map<EvictionPolicy, Comparator<Entry>> VICTIM_ORDER = victimOrder();

  private final int maxKeys;
  private final EvictionPolicy policy;
  private final Map<String, Entry> keyspace = new LinkedHashMap<>();
  private long clock;
  private String lastEvicted;

  MiniRedis(int maxKeys, EvictionPolicy policy) {
    this.maxKeys = maxKeys;
    this.policy = policy;
  }

  long clock() {
    return clock;
  }

  void advanceClock(long ticks) {
    clock += ticks;
  }

  int size() {
    return keyspace.size();
  }

  Set<String> keys() {
    return new LinkedHashSet<>(keyspace.keySet());
  }

  String lastEvicted() {
    return lastEvicted;
  }

  String setString(String key, String value, Long ttlTicks, boolean keepTtl) {
    admitNewKey(key);
    Entry existing = keyspace.get(key);
    Long expireAt = null;
    if (ttlTicks != null) {
      expireAt = clock + ttlTicks;
    } else if (keepTtl && existing != null) {
      expireAt = existing.expireAtTick;
    }
    Entry entry = new Entry(RedisType.STRING, value, clock);
    entry.expireAtTick = expireAt;
    keyspace.put(key, entry);
    return lastEvicted;
  }

  Optional<String> get(String key) {
    Entry entry = require(key, RedisType.STRING);
    return entry == null ? Optional.empty() : Optional.of((String) entry.value);
  }

  long incr(String key) {
    Entry entry = require(key, RedisType.STRING);
    long next = (entry == null ? 0L : Long.parseLong((String) entry.value)) + 1;
    if (entry == null) {
      admitNewKey(key);
      keyspace.put(key, new Entry(RedisType.STRING, Long.toString(next), clock));
    } else {
      entry.value = Long.toString(next);
    }
    return next;
  }

  void hset(String key, String field, String value) {
    hash(getOrCreate(key, RedisType.HASH, LinkedHashMap::new)).put(field, value);
  }

  Optional<String> hget(String key, String field) {
    Entry entry = require(key, RedisType.HASH);
    return entry == null ? Optional.empty() : Optional.ofNullable(hash(entry).get(field));
  }

  long hincrby(String key, String field, long delta) {
    Map<String, String> hash = hash(getOrCreate(key, RedisType.HASH, LinkedHashMap::new));
    long next = Long.parseLong(hash.getOrDefault(field, "0")) + delta;
    hash.put(field, Long.toString(next));
    return next;
  }

  Map<String, String> hgetAll(String key) {
    Entry entry = require(key, RedisType.HASH);
    return entry == null ? Map.of() : Map.copyOf(hash(entry));
  }

  void rpush(String key, String value) {
    list(getOrCreate(key, RedisType.LIST, ArrayDeque::new)).addLast(value);
  }

  void lpush(String key, String value) {
    list(getOrCreate(key, RedisType.LIST, ArrayDeque::new)).addFirst(value);
  }

  Optional<String> rpop(String key) {
    Entry entry = require(key, RedisType.LIST);
    return entry == null ? Optional.empty() : Optional.ofNullable(list(entry).pollLast());
  }

  Optional<String> lpop(String key) {
    Entry entry = require(key, RedisType.LIST);
    return entry == null ? Optional.empty() : Optional.ofNullable(list(entry).pollFirst());
  }

  List<String> lrange(String key) {
    Entry entry = require(key, RedisType.LIST);
    return entry == null ? List.of() : List.copyOf(list(entry));
  }

  boolean sadd(String key, String member) {
    return set(getOrCreate(key, RedisType.SET, LinkedHashSet::new)).add(member);
  }

  boolean sismember(String key, String member) {
    Entry entry = require(key, RedisType.SET);
    return entry != null && set(entry).contains(member);
  }

  Set<String> sinter(String keyA, String keyB) {
    Entry a = require(keyA, RedisType.SET);
    Entry b = require(keyB, RedisType.SET);
    if (a == null || b == null) {
      return Set.of();
    }
    return set(a).stream()
        .filter(set(b)::contains)
        .collect(LinkedHashSet::new, Set::add, Set::addAll);
  }

  void zadd(String key, String member, double score) {
    zset(getOrCreate(key, RedisType.ZSET, ZSet::new)).add(member, score);
  }

  List<String> zrevrange(String key, int start, int end) {
    Entry entry = require(key, RedisType.ZSET);
    return entry == null ? List.of() : zset(entry).revRange(start, end);
  }

  int zrevrank(String key, String member) {
    Entry entry = require(key, RedisType.ZSET);
    return entry == null ? -1 : zset(entry).revRank(member);
  }

  long ttl(String key) {
    Entry entry = peek(key);
    if (entry == null) {
      return -2;
    }
    return entry.expireAtTick == null ? -1 : entry.expireAtTick - clock;
  }

  int activeExpireCycle() {
    List<String> expired =
        keyspace.entrySet().stream()
            .filter(e -> e.getValue().expireAtTick != null && clock >= e.getValue().expireAtTick)
            .map(Map.Entry::getKey)
            .toList();
    expired.forEach(keyspace::remove);
    return expired.size();
  }

  private Entry live(String key) {
    Entry entry = peek(key);
    if (entry != null) {
      entry.lastAccessTick = clock;
      entry.freq++;
    }
    return entry;
  }

  private Entry peek(String key) {
    Entry entry = keyspace.get(key);
    if (entry == null) {
      return null;
    }
    if (entry.expireAtTick != null && clock >= entry.expireAtTick) {
      keyspace.remove(key);
      return null;
    }
    return entry;
  }

  private Entry require(String key, RedisType type) {
    Entry entry = live(key);
    if (entry != null && entry.type != type) {
      throw new IllegalStateException("WRONGTYPE key '" + key + "' holds " + entry.type);
    }
    return entry;
  }

  private Entry getOrCreate(String key, RedisType type, Supplier<Object> factory) {
    Entry entry = require(key, type);
    if (entry == null) {
      admitNewKey(key);
      entry = new Entry(type, factory.get(), clock);
      keyspace.put(key, entry);
    }
    return entry;
  }

  private void admitNewKey(String key) {
    lastEvicted = null;
    if (keyspace.containsKey(key) || keyspace.size() < maxKeys) {
      return;
    }
    if (policy == EvictionPolicy.NOEVICTION) {
      throw new WriteRejectedException(
          "OOM: noeviction rejects the write to new key '" + key + "'");
    }
    lastEvicted = evictionVictim();
    keyspace.remove(lastEvicted);
  }

  private String evictionVictim() {
    Comparator<Entry> byPolicy = VICTIM_ORDER.get(policy);
    return keyspace.entrySet().stream()
        .min(Map.Entry.comparingByValue(byPolicy))
        .map(Map.Entry::getKey)
        .orElseThrow();
  }

  private static Map<EvictionPolicy, Comparator<Entry>> victimOrder() {
    Comparator<Entry> leastRecentlyUsed = Comparator.comparingLong(entry -> entry.lastAccessTick);
    Map<EvictionPolicy, Comparator<Entry>> order = new EnumMap<>(EvictionPolicy.class);
    order.put(EvictionPolicy.ALLKEYS_LRU, leastRecentlyUsed);
    order.put(
        EvictionPolicy.ALLKEYS_LFU,
        Comparator.comparingLong((Entry entry) -> entry.freq)
            .thenComparingLong(entry -> entry.lastAccessTick));
    return order;
  }

  @SuppressWarnings("unchecked")
  private Map<String, String> hash(Entry entry) {
    return (Map<String, String>) entry.value;
  }

  @SuppressWarnings("unchecked")
  private Deque<String> list(Entry entry) {
    return (Deque<String>) entry.value;
  }

  @SuppressWarnings("unchecked")
  private Set<String> set(Entry entry) {
    return (Set<String>) entry.value;
  }

  private ZSet zset(Entry entry) {
    return (ZSet) entry.value;
  }
}
