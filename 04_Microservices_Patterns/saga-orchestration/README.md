# Saga orchestration with compensation — core mechanism demo

A runnable `main()` that models a **distributed transaction across three services** the only way
microservices can do one: a **saga** of local transactions with **compensating actions**, driven by an
**orchestrator**. It mirrors the PDF's failing-payment walkthrough.

## What each class does

- **`SagaStep`** — one step: a `name`, an `action` (a local transaction that may throw
  `SagaFailedException`), and a **compensation** (the inverse transaction).
- **`SagaOrchestrator`** — runs the steps in order, recording the completed ones. If any step throws,
  it runs the completed steps' compensations **in reverse order** and reports the saga failed —
  compensation is a *new forward transaction*, not a rollback, because the intermediate states were
  already visible.
- **`OrderService`** / **`InventoryService`** / **`PaymentService`** — each owns its own state (order
  status, stock, captured payments). Steps: `Order.create` (PENDING) → `Inventory.reserve` →
  `Payment.charge` → `Order.confirm`, each with its compensation (`cancel`, `release`, `refund`). The
  inventory and payment services are **idempotent** (a repeated reserve/charge for the same order is a
  no-op) so at-least-once retries don't double-apply.
- **`SagaDemo`** — three scenarios.

## What the demo prints

1. **Happy path** — all four steps commit; the order ends `CONFIRMED`, stock is reduced, payment
   captured — with the note that each step was its own DB commit (no cross-service ACID).
2. **Failure + compensation** — `Payment.charge` is declined, so the orchestrator compensates in
   reverse (`release` the reservation, `cancel` the order); stock is restored and the order ends
   `CANCELLED`. Notes that PENDING/reserved states were user-visible, so irreversible steps (email,
   shipment) belong last.
3. **Idempotent retries** — reserving and charging the same order twice deducts stock once and captures
   once.

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp saga-orchestration/target/classes \
  com.codivora.education.backend.micro.saga.SagaDemo
```

## Trade-offs & edge cases (from the PDF)

- **No 2PC across services** — it blocks, the coordinator is a SPOF, and most brokers/NoSQL don't
  support it; a saga with compensations is the answer.
- **Compensation ≠ rollback** — it's a new inverse transaction, and some steps (a sent email) can't be
  undone, so **order the saga with irreversible steps last**.
- **Every step must be idempotent** — at-least-once retries mean a step can run twice.
- **Orchestration vs choreography** — orchestration (used here) makes the flow explicit and auditable
  (payments almost always end up orchestrated); choreography via events fits 2–3 simple steps.
