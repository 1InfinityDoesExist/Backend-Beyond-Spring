package com.codivora.education.backend.micro.saga;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

final class SagaOrchestrator {
  boolean execute(String sagaName, List<SagaStep> steps) {
    System.out.println("  saga '" + sagaName + "' start:");
    List<SagaStep> completed = new ArrayList<>();
    for (SagaStep step : steps) {
      try {
        System.out.println("    -> " + step.name());
        step.action().run();
        completed.add(step);
      } catch (SagaFailedException failure) {
        System.out.println("    x  " + step.name() + " FAILED: " + failure.getMessage());
        compensate(completed);
        System.out.println("  saga '" + sagaName + "' result: FAILED (compensated)");
        return false;
      }
    }
    System.out.println("  saga '" + sagaName + "' result: COMMITTED");
    return true;
  }

  private void compensate(List<SagaStep> completed) {
    IntStream.range(0, completed.size())
        .map(index -> completed.size() - 1 - index)
        .mapToObj(completed::get)
        .forEach(
            step -> {
              System.out.println(
                  "    <~ compensate " + step.name() + " (new forward txn, not a rollback)");
              step.compensation().run();
            });
  }
}
