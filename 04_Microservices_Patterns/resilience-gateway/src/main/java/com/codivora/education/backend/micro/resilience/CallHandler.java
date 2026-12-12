package com.codivora.education.backend.micro.resilience;

@FunctionalInterface
interface CallHandler {
  String call();
}
