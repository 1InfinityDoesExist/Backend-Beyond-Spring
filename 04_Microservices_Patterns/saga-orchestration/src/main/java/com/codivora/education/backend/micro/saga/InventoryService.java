package com.codivora.education.backend.micro.saga;

import java.util.HashSet;
import java.util.Set;

final class InventoryService {
  private int stock;
  private final Set<String> reserved = new HashSet<>();

  InventoryService(int stock) {
    this.stock = stock;
  }

  void reserve(String orderId, int quantity) {
    if (reserved.contains(orderId)) {
      System.out.println("       inventory: " + orderId + " already reserved (idempotent no-op)");
      return;
    }
    if (stock < quantity) {
      throw new SagaFailedException("out of stock (have " + stock + ", need " + quantity + ")");
    }
    stock -= quantity;
    reserved.add(orderId);
    System.out.println(
        "       inventory: reserved " + quantity + " for " + orderId + ", stock now " + stock);
  }

  void release(String orderId, int quantity) {
    if (!reserved.remove(orderId)) {
      return;
    }
    stock += quantity;
    System.out.println(
        "       inventory: released " + quantity + " for " + orderId + ", stock now " + stock);
  }

  int stock() {
    return stock;
  }
}
