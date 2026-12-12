package com.codivora.education.backend.micro.resilience;

final class ToggleBackend implements CallHandler {
  private final String okBody;
  private boolean down;

  ToggleBackend(String okBody) {
    this.okBody = okBody;
  }

  void setDown(boolean down) {
    this.down = down;
  }

  @Override
  public String call() {
    if (down) {
      throw new ServiceUnavailableException("downstream is down");
    }
    return okBody;
  }
}
