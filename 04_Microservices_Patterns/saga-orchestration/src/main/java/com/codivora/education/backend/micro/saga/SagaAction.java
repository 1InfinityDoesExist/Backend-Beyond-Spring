package com.codivora.education.backend.micro.saga;

@FunctionalInterface
interface SagaAction {
  void run();
}
