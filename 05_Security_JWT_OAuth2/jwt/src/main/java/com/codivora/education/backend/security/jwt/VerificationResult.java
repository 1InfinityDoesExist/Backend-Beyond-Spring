package com.codivora.education.backend.security.jwt;

import java.util.Map;

record VerificationResult(boolean valid, String reason, Map<String, Object> claims) {
  static VerificationResult valid(Map<String, Object> claims) {
    return new VerificationResult(true, "ok", claims);
  }

  static VerificationResult invalid(String reason) {
    return new VerificationResult(false, reason, Map.of());
  }
}
