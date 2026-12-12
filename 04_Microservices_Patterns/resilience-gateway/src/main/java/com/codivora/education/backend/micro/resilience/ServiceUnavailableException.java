package com.codivora.education.backend.micro.resilience;

final class ServiceUnavailableException extends RuntimeException {
  ServiceUnavailableException(String message) {
    super(message);
  }
}
