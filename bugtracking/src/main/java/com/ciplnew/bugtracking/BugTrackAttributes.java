package com.ciplnew.bugtracking;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BugTrackAttributes {

  private final @NotNull Map<String, BugTrackAttribute> attributes;

  private BugTrackAttributes(final @NotNull Map<String, BugTrackAttribute> attributes) {
    this.attributes = attributes;
  }

  public void add(final @Nullable BugTrackAttribute attribute) {
    if (attribute == null) {
      return;
    }
    attributes.put(attribute.getName(), attribute);
  }

  public @NotNull Map<String, BugTrackAttribute> getAttributes() {
    return attributes;
  }

  public static @NotNull BugTrackAttributes of(final @Nullable BugTrackAttribute... attributes) {
    if (attributes == null) {
      return new BugTrackAttributes(new ConcurrentHashMap<>());
    }
    final @NotNull BugTrackAttributes bugtrackAttributes =
        new BugTrackAttributes(new ConcurrentHashMap<>(attributes.length));
    for (BugTrackAttribute attribute : attributes) {
      bugtrackAttributes.add(attribute);
    }
    return bugtrackAttributes;
  }

  public static @NotNull BugTrackAttributes fromMap(final @Nullable Map<String, Object> attributes) {
    if (attributes == null) {
      return new BugTrackAttributes(new ConcurrentHashMap<>());
    }
    final @NotNull BugTrackAttributes bugtrackAttributes =
        new BugTrackAttributes(new ConcurrentHashMap<>(attributes.size()));
    for (Map.Entry<String, Object> attribute : attributes.entrySet()) {
      final @Nullable String key = attribute.getKey();
      if (key != null) {
        bugtrackAttributes.add(BugTrackAttribute.named(key, attribute.getValue()));
      }
    }

    return bugtrackAttributes;
  }
}
