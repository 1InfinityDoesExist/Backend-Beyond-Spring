package com.codivora.education.backend.redis;

enum EvictionPolicy {
  NOEVICTION,
  ALLKEYS_LRU,
  ALLKEYS_LFU
}
