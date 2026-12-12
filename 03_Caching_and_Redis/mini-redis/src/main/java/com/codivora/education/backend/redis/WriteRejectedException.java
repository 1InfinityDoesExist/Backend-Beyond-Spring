package com.codivora.education.backend.redis;

final class WriteRejectedException extends RuntimeException {
  WriteRejectedException(String message) {
    super(message);
  }
}
