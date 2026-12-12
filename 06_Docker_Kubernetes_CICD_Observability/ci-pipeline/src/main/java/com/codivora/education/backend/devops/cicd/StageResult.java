package com.codivora.education.backend.devops.cicd;

record StageResult(boolean passed, String detail) {
  static StageResult pass(String detail) {
    return new StageResult(true, detail);
  }

  static StageResult fail(String detail) {
    return new StageResult(false, detail);
  }
}
