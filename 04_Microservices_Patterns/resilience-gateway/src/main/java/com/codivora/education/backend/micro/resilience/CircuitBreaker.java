package com.codivora.education.backend.micro.resilience;

import java.util.function.Supplier;

final class CircuitBreaker {
  private enum State {
    CLOSED,
    OPEN,
    HALF_OPEN
  }

  private final String name;
  private final int failureThreshold;
  private final long cooldownTicks;
  private State state = State.CLOSED;
  private int consecutiveFailures;
  private long openedAtTick;

  CircuitBreaker(String name, int failureThreshold, long cooldownTicks) {
    this.name = name;
    this.failureThreshold = failureThreshold;
    this.cooldownTicks = cooldownTicks;
  }

  <T> T execute(long now, Supplier<T> action) {
    if (state == State.OPEN && now - openedAtTick >= cooldownTicks) {
      transition(State.HALF_OPEN, "cooldown elapsed; probing");
    }
    if (state == State.OPEN) {
      throw new CircuitOpenException("breaker " + name + " OPEN, failing fast");
    }
    try {
      T result = action.get();
      recordSuccess();
      return result;
    } catch (ServiceUnavailableException failure) {
      recordFailure(now);
      throw failure;
    }
  }

  private void recordSuccess() {
    consecutiveFailures = 0;
    if (state == State.HALF_OPEN) {
      transition(State.CLOSED, "probe succeeded; full traffic resumes");
    }
  }

  private void recordFailure(long now) {
    consecutiveFailures++;
    if (state == State.HALF_OPEN) {
      openedAtTick = now;
      transition(State.OPEN, "probe failed; back off again");
    } else if (consecutiveFailures >= failureThreshold) {
      openedAtTick = now;
      transition(State.OPEN, consecutiveFailures + " consecutive failures; stop the cascade");
    }
  }

  private void transition(State next, String reason) {
    System.out.println(
        "      [breaker " + name + "] " + state + " -> " + next + " (" + reason + ")");
    state = next;
  }
}
