package com.codivora.education.backend.micro.saga;

import java.util.LinkedHashMap;
import java.util.Map;

final class OrderService {
  private final Map<String, String> status = new LinkedHashMap<>();

  void create(String orderId) {
    status.put(orderId, "PENDING");
    System.out.println("       order " + orderId + " -> PENDING (visible to the user)");
  }

  void confirm(String orderId) {
    status.put(orderId, "CONFIRMED");
    System.out.println("       order " + orderId + " -> CONFIRMED");
  }

  void cancel(String orderId) {
    status.put(orderId, "CANCELLED");
    System.out.println("       order " + orderId + " -> CANCELLED");
  }

  String status(String orderId) {
    return status.get(orderId);
  }
}
