package com.codivora.education.backend.devops.rollout;

final class Pod {
  private final String id;
  private final String version;
  private boolean ready;
  private int restarts;

  Pod(String id, String version) {
    this.id = id;
    this.version = version;
  }

  String id() {
    return id;
  }

  String version() {
    return version;
  }

  boolean ready() {
    return ready;
  }

  int restarts() {
    return restarts;
  }

  Pod becomeReady() {
    this.ready = true;
    return this;
  }

  void failReadiness() {
    this.ready = false;
  }

  void restart() {
    this.restarts++;
    this.ready = false;
  }
}
