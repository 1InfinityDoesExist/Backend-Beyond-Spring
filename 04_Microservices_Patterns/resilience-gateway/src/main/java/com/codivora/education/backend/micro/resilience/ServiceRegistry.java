package com.codivora.education.backend.micro.resilience;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ServiceRegistry {
  private final Map<String, List<Instance>> instances = new LinkedHashMap<>();

  void register(Instance instance) {
    instances.computeIfAbsent(instance.serviceName(), ignored -> new ArrayList<>()).add(instance);
  }

  List<Instance> healthy(String serviceName) {
    return instances.getOrDefault(serviceName, List.of()).stream()
        .filter(Instance::healthy)
        .toList();
  }

  void markDown(String serviceName, String instanceId) {
    instances.getOrDefault(serviceName, List.of()).stream()
        .filter(instance -> instance.id().equals(instanceId))
        .forEach(instance -> instance.setHealthy(false));
  }

  List<String> healthyIds(String serviceName) {
    return healthy(serviceName).stream().map(Instance::id).toList();
  }
}
