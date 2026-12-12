package com.codivora.education.backend.micro.resilience;

final class FlakyBackend implements CallHandler {
  private final int failFirst;
  private final String okBody;
  private int calls;

  FlakyBackend(int failFirst, String okBody) {
    this.failFirst = failFirst;
    this.okBody = okBody;
  }

  @Override
  public String call() {
    calls++;
    if (calls <= failFirst) {
      throw new ServiceUnavailableException("transient error on call " + calls);
    }
    return okBody;
  }
}
