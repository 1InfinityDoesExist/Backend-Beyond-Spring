package com.codivora.education.backend.reqsec;

import java.util.Map;

final class Client {
  private final String clientId;
  private final String secret;

  Client(String clientId, String secret) {
    this.clientId = clientId;
    this.secret = secret;
  }

  Request build(
      String path,
      String body,
      Map<String, String> params,
      String idempotencyKey,
      long timestamp,
      String nonce) {
    String signature = Hmac.sign(secret, Request.canonical(clientId, path, body, timestamp, nonce));
    return new Request(clientId, path, body, params, idempotencyKey, timestamp, nonce, signature);
  }
}
