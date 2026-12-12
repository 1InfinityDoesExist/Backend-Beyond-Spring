package com.codivora.education.backend.security.jwt;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

final class Json {
  private Json() {}

  static String encode(Map<String, Object> fields) {
    return fields.entrySet().stream()
        .map(entry -> "\"" + entry.getKey() + "\":" + encodeValue(entry.getValue()))
        .collect(Collectors.joining(",", "{", "}"));
  }

  static Map<String, Object> decode(String json) {
    String body = json.substring(1, json.length() - 1);
    if (body.isBlank()) {
      return Map.of();
    }
    return Arrays.stream(body.split(","))
        .map(pair -> pair.split(":", 2))
        .collect(
            LinkedHashMap::new,
            (map, keyValue) -> map.put(unquote(keyValue[0]), parseValue(keyValue[1])),
            Map::putAll);
  }

  private static String encodeValue(Object value) {
    return value instanceof Number ? value.toString() : "\"" + value + "\"";
  }

  private static Object parseValue(String raw) {
    String trimmed = raw.trim();
    return trimmed.startsWith("\"") ? unquote(trimmed) : Long.valueOf(trimmed);
  }

  private static String unquote(String token) {
    String trimmed = token.trim();
    return trimmed.startsWith("\"") ? trimmed.substring(1, trimmed.length() - 1) : trimmed;
  }
}
