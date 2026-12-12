# Docker, Kubernetes, CI/CD & Observability — Spring Boot examples

Runnable demos of the core mechanisms behind "Docker, Kubernetes, CI/CD & Observability".

- **`rollout-simulator/`** — a plain-Java `main()` that simulates the three deploy strategies (rolling,
  blue-green, canary with metric-gated auto-rollback) and the health probes (liveness restarts,
  readiness routes), including the DB-in-liveness restart-storm trap.
- **`ci-pipeline/`** — a plain-Java `main()` that models a CI/CD pipeline as ordered stages: build the
  image once and promote the same artifact through staging to prod, with fail-fast on a red stage.

## Build & run

```bash
mvn -q -o compile
java -cp rollout-simulator/target/classes \
  com.codivora.education.backend.devops.rollout.RolloutDemo
java -cp ci-pipeline/target/classes \
  com.codivora.education.backend.devops.cicd.CiPipelineDemo
```

Aggregator POM: `packaging=pom`, parent `spring-boot-starter-parent:3.5.16`, Java 21, groupId
`com.codivora.education`.
