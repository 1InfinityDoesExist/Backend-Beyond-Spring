package com.codivora.education.backend.reqsec;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

final class Validator {
  private static final Map<String, Pattern> RULES = buildRules();

  private Validator() {}

  static Optional<String> validate(Map<String, String> params) {
    return RULES.entrySet().stream()
        .filter(rule -> !rule.getValue().matcher(params.getOrDefault(rule.getKey(), "")).matches())
        .map(
            rule ->
                rule.getKey()
                    + "='"
                    + params.getOrDefault(rule.getKey(), "")
                    + "' fails allow-list "
                    + rule.getValue())
        .findFirst();
  }

  private static Map<String, Pattern> buildRules() {
    Map<String, Pattern> rules = new LinkedHashMap<>();
    rules.put("country", Pattern.compile("^[A-Z]{2}$"));
    rules.put("amount", Pattern.compile("^[1-9][0-9]{0,6}$"));
    return rules;
  }
}
