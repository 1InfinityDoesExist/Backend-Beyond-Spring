package com.codivora.education.backend.redis;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableSet;
import java.util.TreeSet;

final class ZSet {
  private final Map<String, Double> scores = new HashMap<>();
  private final NavigableSet<String> ordered =
      new TreeSet<>(
          Comparator.comparingDouble((String member) -> scores.get(member))
              .reversed()
              .thenComparing(Comparator.naturalOrder()));

  void add(String member, double score) {
    if (scores.containsKey(member)) {
      ordered.remove(member);
    }
    scores.put(member, score);
    ordered.add(member);
  }

  List<String> revRange(int start, int end) {
    List<String> all = new ArrayList<>(ordered);
    if (all.isEmpty() || start >= all.size()) {
      return List.of();
    }
    return all.subList(start, Math.min(end, all.size() - 1) + 1);
  }

  int revRank(String member) {
    return scores.containsKey(member) ? new ArrayList<>(ordered).indexOf(member) : -1;
  }

  Double score(String member) {
    return scores.get(member);
  }
}
