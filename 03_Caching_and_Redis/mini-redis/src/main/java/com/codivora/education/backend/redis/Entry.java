package com.codivora.education.backend.redis;

final class Entry {
  final RedisType type;
  Object value;
  Long expireAtTick;
  long lastAccessTick;
  long freq;

  Entry(RedisType type, Object value, long clock) {
    this.type = type;
    this.value = value;
    this.lastAccessTick = clock;
    this.freq = 1;
  }
}
