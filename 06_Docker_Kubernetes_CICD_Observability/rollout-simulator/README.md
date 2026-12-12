# Deployment rollout simulator + probes — core mechanism demo

A runnable `main()` that simulates the three Kubernetes deploy strategies — **rolling**, **blue-green**,
**canary** — and the health-probe model — **liveness restarts, readiness routes** — including the
DB-in-liveness restart-storm trap. It mirrors the PDF's deploy-strategy and probe sections.

## What each class does

- **`Pod`** — one pod with a `version`, a `ready` flag (readiness), and a `restarts` counter.
  `becomeReady`, `failReadiness`, and `restart` model the state changes a rollout and the probes drive.
- **`RolloutDemo`** — five sections that each build small pod lists and print the resulting state.

## What the demo prints

1. **Rolling update** — with `maxSurge=1, maxUnavailable=1`, pods are replaced one wave at a time; each
   new v2 pod must pass readiness before an old v1 pod is retired, so both versions coexist (which is
   why the API/schema must be backward-compatible) and there is zero downtime.
2. **Blue-green** — a full v2 environment is stood up and smoke-tested (2x infra briefly), the router
   flips to it instantly, and a problem flips it back in seconds.
3. **Canary** — a healthy v2 ramps `5 → 25 → 50 → 100%` while error rate and p99 stay within the gate;
   a bad v2 breaches the gate at 5% and auto-rolls-back — the metric gate is what makes a canary more
   than a slow, hopeful rollout.
4. **Probes** — a pod that fails **readiness** is removed from the Service endpoints (no restart) and
   rejoins when it recovers; a pod that fails **liveness** is restarted by the kubelet.
5. **The DB-in-liveness trap** — a DB blip against a liveness probe restarts every pod at once (cold
   caches, connection stampede — a blip becomes an outage); the same blip against a readiness probe
   only removes them from endpoints with zero restarts. Dependencies belong in readiness.

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp rollout-simulator/target/classes \
  com.codivora.education.backend.devops.rollout.RolloutDemo
```

## Trade-offs & edge cases (from the PDF)

- The strategy grading axis is **blast radius vs cost vs rollback speed**: rolling (cheapest, blast
  radius grows with the wave), blue-green (2x infra, seconds to roll back), canary (smallest blast
  radius, needs traffic splitting + solid metrics).
- **All three run two versions at once**, so DB migrations must be expand → migrate → contract, never
  rename-in-place mid-rollout.
- **"Liveness restarts, readiness routes"** — a liveness probe must never test anything a restart
  can't fix.
