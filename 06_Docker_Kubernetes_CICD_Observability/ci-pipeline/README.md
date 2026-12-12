# CI/CD pipeline stage model — core mechanism demo

A runnable `main()` that models a CI/CD pipeline as an ordered list of stages, showing the two ideas the
PDF marks as seniority signals: **build the image once and promote the same artifact**, and **fail-fast**
(a red stage stops the pipeline).

## What each class does

- **`Stage`** — a named pipeline step backed by a `Supplier<StageResult>` (the work it does).
- **`StageResult`** — `passed` plus a human `detail`, with `pass(...)`/`fail(...)` factories.
- **`Pipeline`** — runs stages in order, printing `[PASS]`/`[FAIL]`; once a stage fails it marks the
  rest `[SKIP]` (fail-fast) and reports the pipeline red.
- **`BuildContext`** — carries the built image tag between stages so later stages **promote** it rather
  than rebuild.
- **`CiPipelineDemo`** — two runs.

## What the demo prints

1. **Green pipeline** — checkout → compile → unit tests → static analysis → CVE scan → integration
   tests → **build image once (tagged by git SHA)** → push → deploy to staging → smoke → **promote the
   same image to prod (canary, metric-gated)**. Ends by noting staging and prod ran the identical
   artifact (rebuilding per environment would test something else).
2. **Fail-fast** — a failing unit-test stage stops the pipeline; the build/deploy stages are skipped
   and no image is ever built, so broken code never reaches a registry or a cluster.

## Run it

```bash
mvn -q -o compile          # or: mvn -q compile   (first run, online)
java -cp ci-pipeline/target/classes \
  com.codivora.education.backend.devops.cicd.CiPipelineDemo
```

## Trade-offs & edge cases (from the PDF)

- **Build once, promote everywhere** — tag the image by git SHA (never `latest`) and move that exact
  artifact through environments; rebuilding per env means you tested a different image.
- **Fail-fast** keeps small batches cheap: the earliest cheap checks (compile, unit tests) gate the
  expensive ones (integration tests, image build, deploy).
- **Continuous delivery vs deployment** is a policy difference on the last gate (a human approves vs
  every green build ships), not a tooling one — the same pipeline, one extra approval step.
