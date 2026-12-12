package com.codivora.education.backend.devops.cicd;

import java.util.List;

public final class CiPipelineDemo {
  private static final String SHA = "a1b2c3d";

  private CiPipelineDemo() {}

  public static void main(String[] args) {
    greenPipeline();
    failingPipeline();
  }

  private static void greenPipeline() {
    System.out.println(
        "=== A. A green pipeline: build the image ONCE, then promote the same artifact ===");
    BuildContext context = new BuildContext();
    List<Stage> stages =
        List.of(
            new Stage("checkout", () -> StageResult.pass("commit " + SHA)),
            new Stage("compile", () -> StageResult.pass("javac OK")),
            new Stage("unit tests", () -> StageResult.pass("128 passed")),
            new Stage("static analysis", () -> StageResult.pass("no blocker issues")),
            new Stage("dependency + image CVE scan", () -> StageResult.pass("0 critical CVEs")),
            new Stage("integration tests (Testcontainers)", () -> StageResult.pass("22 passed")),
            new Stage(
                "build image ONCE",
                () -> {
                  context.setImage("orders:" + SHA);
                  return StageResult.pass(
                      "built " + context.image() + " (immutable, tagged by git SHA)");
                }),
            new Stage("push to registry", () -> StageResult.pass("pushed " + context.image())),
            new Stage(
                "deploy to staging",
                () -> StageResult.pass("deployed " + context.image() + " (same artifact)")),
            new Stage("smoke / e2e on staging", () -> StageResult.pass("green")),
            new Stage(
                "promote to prod (canary, metric-gated)",
                () -> StageResult.pass("promoted " + context.image() + " - NOT rebuilt")));
    new Pipeline().run("orders @ " + SHA, stages);
    System.out.println(
        "  build-once-promote-everywhere: staging and prod both ran "
            + context.image()
            + " (rebuilding per env would test a different artifact)");
  }

  private static void failingPipeline() {
    System.out.println(
        "\n=== B. Fail-fast: a red stage stops the pipeline; later stages are skipped ===");
    BuildContext context = new BuildContext();
    List<Stage> stages =
        List.of(
            new Stage("checkout", () -> StageResult.pass("commit deadbee")),
            new Stage("compile", () -> StageResult.pass("javac OK")),
            new Stage(
                "unit tests", () -> StageResult.fail("3 failed (NullPointer in OrderService)")),
            new Stage("static analysis", () -> StageResult.pass("unused")),
            new Stage(
                "build image ONCE",
                () -> {
                  context.setImage("orders:deadbee");
                  return StageResult.pass("built " + context.image());
                }),
            new Stage("deploy to staging", () -> StageResult.pass("deployed")));
    new Pipeline().run("orders @ deadbee", stages);
    System.out.println(
        "  no image was built ("
            + context.image()
            + "): broken code never reaches a registry or a cluster");
  }
}
