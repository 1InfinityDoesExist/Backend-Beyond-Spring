package com.codivora.education.backend.reqsec;

final class TokenBucket {
  private final int capacity;
  private final double refillPerTick;
  private double tokens;
  private long lastRefillTick;

  TokenBucket(int capacity, double refillPerTick) {
    this.capacity = capacity;
    this.refillPerTick = refillPerTick;
    this.tokens = capacity;
  }

  boolean tryConsume(long now) {
    refill(now);
    if (tokens >= 1.0) {
      tokens -= 1.0;
      return true;
    }
    return false;
  }

  private void refill(long now) {
    long elapsed = now - lastRefillTick;
    if (elapsed > 0) {
      tokens = Math.min(capacity, tokens + elapsed * refillPerTick);
      lastRefillTick = now;
    }
  }
}
