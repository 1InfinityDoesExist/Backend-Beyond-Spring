package com.codivora.education.backend.micro.saga;

import java.math.BigDecimal;
import java.util.List;

public final class SagaDemo {
  private static final int QUANTITY = 2;
  private static final BigDecimal AMOUNT = new BigDecimal("49.99");

  private SagaDemo() {}

  public static void main(String[] args) {
    happyPath();
    failureWithCompensation();
    idempotentRetries();
  }

  private static void happyPath() {
    System.out.println("=== A. Saga happy path: 3 local transactions across 3 services commit ===");
    OrderService orders = new OrderService();
    InventoryService inventory = new InventoryService(5);
    PaymentService payments = new PaymentService();
    new SagaOrchestrator()
        .execute("place-order ORD-1", steps(orders, inventory, payments, "ORD-1", false));
    System.out.println(
        "  final: order="
            + orders.status("ORD-1")
            + ", stock="
            + inventory.stock()
            + " (each step was its own DB commit, no cross-service ACID)");
  }

  private static void failureWithCompensation() {
    System.out.println("\n=== B. Saga failure: payment declines -> compensate in reverse ===");
    OrderService orders = new OrderService();
    InventoryService inventory = new InventoryService(5);
    PaymentService payments = new PaymentService();
    new SagaOrchestrator()
        .execute("place-order ORD-2", steps(orders, inventory, payments, "ORD-2", true));
    System.out.println(
        "  final: order="
            + orders.status("ORD-2")
            + ", stock="
            + inventory.stock()
            + " (stock restored, order cancelled)");
    System.out.println(
        "  note: PENDING + reserved states WERE visible; put irreversible steps (email, shipment) last");
  }

  private static void idempotentRetries() {
    System.out.println(
        "\n=== C. Idempotent steps: at-least-once retries must not double-apply ===");
    InventoryService inventory = new InventoryService(5);
    PaymentService payments = new PaymentService();
    inventory.reserve("ORD-3", QUANTITY);
    inventory.reserve("ORD-3", QUANTITY);
    payments.charge("ORD-3", AMOUNT, false);
    payments.charge("ORD-3", AMOUNT, false);
    System.out.println(
        "  retried reserve + charge -> stock="
            + inventory.stock()
            + " (deducted once, captured once)");
  }

  private static List<SagaStep> steps(
      OrderService orders,
      InventoryService inventory,
      PaymentService payments,
      String orderId,
      boolean declinePayment) {
    return List.of(
        new SagaStep("Order.create", () -> orders.create(orderId), () -> orders.cancel(orderId)),
        new SagaStep(
            "Inventory.reserve",
            () -> inventory.reserve(orderId, QUANTITY),
            () -> inventory.release(orderId, QUANTITY)),
        new SagaStep(
            "Payment.charge",
            () -> payments.charge(orderId, AMOUNT, declinePayment),
            () -> payments.refund(orderId, AMOUNT)),
        new SagaStep("Order.confirm", () -> orders.confirm(orderId), () -> {}));
  }
}
