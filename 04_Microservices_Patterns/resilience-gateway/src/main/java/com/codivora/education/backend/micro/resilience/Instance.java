package com.codivora.education.backend.micro.resilience;

final class Instance {
  private final String serviceName;
  private final String id;
  private final CallHandler handler;
  private boolean healthy = true;

  Instance(String serviceName, String id, CallHandler handler) {
    this.serviceName = serviceName;
    this.id = id;
    this.handler = handler;
  }

  String serviceName() {
    return serviceName;
  }

  String id() {
    return id;
  }

  boolean healthy() {
    return healthy;
  }

  void setHealthy(boolean healthy) {
    this.healthy = healthy;
  }

  String call() {
    return handler.call();
  }
}
