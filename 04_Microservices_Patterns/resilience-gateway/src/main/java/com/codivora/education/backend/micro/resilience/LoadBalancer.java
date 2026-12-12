package com.codivora.education.backend.micro.resilience;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

final class LoadBalancer {
  private final AtomicInteger counter = new AtomicInteger();

  Instance pick(List<Instance> instances) {
    return instances.get(counter.getAndIncrement() % instances.size());
  }
}
