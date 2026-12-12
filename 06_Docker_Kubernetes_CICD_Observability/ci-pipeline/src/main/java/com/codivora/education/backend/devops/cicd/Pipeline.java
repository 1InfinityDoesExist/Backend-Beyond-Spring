package com.codivora.education.backend.devops.cicd;

import java.util.List;

final class Pipeline {
  boolean run(String name, List<Stage> stages) {
    System.out.println("  pipeline '" + name + "':");
    boolean failed = false;
    for (Stage stage : stages) {
      if (failed) {
        System.out.println("    [SKIP] " + stage.name());
        continue;
      }
      StageResult result = stage.action().get();
      System.out.println(
          "    "
              + (result.passed() ? "[PASS] " : "[FAIL] ")
              + stage.name()
              + " - "
              + result.detail());
      failed = !result.passed();
    }
    System.out.println(
        "  result: " + (failed ? "FAILED (fail-fast: no artifact shipped)" : "GREEN"));
    return !failed;
  }
}
