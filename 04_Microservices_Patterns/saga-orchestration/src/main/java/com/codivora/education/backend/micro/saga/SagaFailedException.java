package com.codivora.education.backend.micro.saga;

final class SagaFailedException extends RuntimeException {
  SagaFailedException(String message) {
    super(message);
  }
}
