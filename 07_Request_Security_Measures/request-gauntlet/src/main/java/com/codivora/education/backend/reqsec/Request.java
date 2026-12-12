package com.codivora.education.backend.reqsec;

import java.util.Map;

record Request(
    String clientId,
    String path,
    String body,
    Map<String, String> params,
    String idempotencyKey,
    long timestamp,
    String nonce,
    String signature) {

  String canonical() {
    return canonical(clientId, path, body, timestamp, nonce);
  }

  static String canonical(String clientId, String path, String body, long timestamp, String nonce) {
    return clientId + "|" + path + "|" + body + "|" + timestamp + "|" + nonce;
  }
}
