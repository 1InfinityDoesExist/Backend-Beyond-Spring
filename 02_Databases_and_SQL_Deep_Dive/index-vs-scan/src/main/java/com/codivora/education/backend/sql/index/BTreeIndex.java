package com.codivora.education.backend.sql.index;

import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.TreeMap;

final class BTreeIndex<K extends Comparable<K>> {
  private final int fanout;
  private final NavigableMap<K, List<Integer>> tree = new TreeMap<>();

  BTreeIndex(int fanout) {
    this.fanout = fanout;
  }

  void insert(K key, int rowId) {
    tree.computeIfAbsent(key, ignored -> new ArrayList<>()).add(rowId);
  }

  int height() {
    return Math.max(1, (int) Math.ceil(Math.log(Math.max(2, tree.size())) / Math.log(fanout)));
  }

  List<Integer> seek(K key) {
    return tree.getOrDefault(key, List.of());
  }

  List<Integer> range(K low, K high) {
    return tree.subMap(low, true, high, true).values().stream().flatMap(List::stream).toList();
  }

  int leavesFor(int matchedKeys) {
    return Math.max(1, (int) Math.ceil((double) matchedKeys / fanout));
  }
}
