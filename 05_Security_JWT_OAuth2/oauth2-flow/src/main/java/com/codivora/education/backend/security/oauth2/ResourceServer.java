package com.codivora.education.backend.security.oauth2;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;

final class ResourceServer {
  private final String secret;

  ResourceServer(String secret) {
    this.secret = secret;
  }

  Response getOrders(String accessToken, long now) {
    String[] parts = accessToken.split("\\.", -1);
    if (parts.length != 2) {
      return new Response(401, "malformed access token");
    }
    if (!Hmac.matches(secret, parts[0], parts[1])) {
      return new Response(401, "bad token signature");
    }
    Map<String, String> claims =
        parse(new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8));
    if (now >= Long.parseLong(claims.get("exp"))) {
      return new Response(401, "access token expired");
    }
    if (!claims.getOrDefault("scope", "").contains("read:orders")) {
      return new Response(403, "missing scope read:orders");
    }
    return new Response(200, "orders for " + claims.get("sub") + " -> [#1001, #1002]");
  }

  private Map<String, String> parse(String payload) {
    return Arrays.stream(payload.split(";"))
        .map(pair -> pair.split("=", 2))
        .collect(
            LinkedHashMap::new, (map, keyValue) -> map.put(keyValue[0], keyValue[1]), Map::putAll);
  }
}
