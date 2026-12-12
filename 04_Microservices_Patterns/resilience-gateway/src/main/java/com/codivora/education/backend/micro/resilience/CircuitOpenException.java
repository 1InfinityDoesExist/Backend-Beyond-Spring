package com.codivora.education.backend.micro.resilience;

final class CircuitOpenException extends RuntimeException {
  CircuitOpenException(String message) {
    super(message);
  }
}
