package com.jediterm.core.compatibility;

import java.util.AbstractMap;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Stand-ins for the few Java 9+ library methods JediTerm uses. Not part of the original JediTerm: added by DonCon, as
 * Arduino IDE 1.x runs on Java 8. See src/jediterm/README.md.
 */
public final class Java8 {
  private Java8() {}

  @SafeVarargs
  public static <T> List<T> listOf(T... items) {
    return Collections.unmodifiableList(Arrays.asList(items));
  }

  public static <K, V> Map.Entry<K, V> entry(K key, V value) {
    return new AbstractMap.SimpleImmutableEntry<>(key, value);
  }

  @SafeVarargs
  public static <K, V> Map<K, V> ofEntries(Map.Entry<? extends K, ? extends V>... entries) {
    Map<K, V> map = new HashMap<>();
    for (Map.Entry<? extends K, ? extends V> entry : entries) {
      map.put(entry.getKey(), entry.getValue());
    }
    return Collections.unmodifiableMap(map);
  }

  public static <T> T requireNonNullElse(T value, T defaultValue) {
    return value != null ? value : Objects.requireNonNull(defaultValue, "defaultValue");
  }

  public static String repeat(String text, int count) {
    if (count < 0) throw new IllegalArgumentException("count is negative: " + count);
    StringBuilder repeated = new StringBuilder(text.length() * count);
    for (int i = 0; i < count; ++i) {
      repeated.append(text);
    }
    return repeated.toString();
  }

  public static String stripTrailing(String text) {
    int end = text.length();
    while (end > 0 && Character.isWhitespace(text.charAt(end - 1))) {
      --end;
    }
    return text.substring(0, end);
  }
}
