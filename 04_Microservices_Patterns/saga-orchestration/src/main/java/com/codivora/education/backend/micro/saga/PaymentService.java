package com.codivora.education.backend.micro.saga;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

final class PaymentService {
  private final Set<String> captured = new HashSet<>();

  void charge(String orderId, BigDecimal amount, boolean decline) {
    if (decline) {
      throw new SagaFailedException("card declined for " + orderId);
    }
    if (captured.add(orderId)) {
      System.out.println("       payment: captured " + amount + " for " + orderId);
    } else {
      System.out.println("       payment: " + orderId + " already captured (idempotent no-op)");
    }
  }

  void refund(String orderId, BigDecimal amount) {
    if (captured.remove(orderId)) {
      System.out.println("       payment: refunded " + amount + " for " + orderId);
    }
  }
}
