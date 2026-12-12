# Kafka & Event-Driven Messaging — Spring Boot examples

Runnable demo of the core mechanism behind "Kafka & Event-Driven Messaging".

- **`broker/`** — a plain-Java `main()` that traces an in-memory append-only log: partitions and keyed
  partitioning (same key → same partition → per-key order), consumer groups (queue within a group,
  pub-sub across groups, idle consumers beyond partition count), offset-commit discipline
  (at-least-once + idempotency vs the at-most-once auto-commit trap), replay by resetting the bookmark,
  and consumer lag as the saturation gauge.

## Build & run

```bash
mvn -q -o compile
java -cp broker/target/classes \
  com.codivora.education.backend.kafka.KafkaDemo
```

Aggregator POM: `packaging=pom`, parent `spring-boot-starter-parent:3.5.16`, Java 21, groupId
`com.codivora.education`.
