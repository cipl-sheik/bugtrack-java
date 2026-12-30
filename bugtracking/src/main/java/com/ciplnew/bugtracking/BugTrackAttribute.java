package com.ciplnew.bugtracking;

import java.util.Collection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BugTrackAttribute {

  private final @NotNull String name;
  private final @Nullable BugTrackAttributeType type;
  private final @Nullable Object value;

  private BugTrackAttribute(
      final @NotNull String name,
      final @Nullable BugTrackAttributeType type,
      final @Nullable Object value) {
    this.name = name;
    this.type = type;
    this.value = value;
  }

  public @NotNull String getName() {
    return name;
  }

  public @Nullable BugTrackAttributeType getType() {
    return type;
  }

  public @Nullable Object getValue() {
    return value;
  }

  public static @NotNull BugTrackAttribute named(
      final @NotNull String name, final @Nullable Object value) {
    return new BugTrackAttribute(name, null, value);
  }

  public static @NotNull BugTrackAttribute booleanAttribute(
      final @NotNull String name, final @Nullable Boolean value) {
    return new BugTrackAttribute(name, BugTrackAttributeType.BOOLEAN, value);
  }

  public static @NotNull BugTrackAttribute integerAttribute(
      final @NotNull String name, final @Nullable Integer value) {
    return new BugTrackAttribute(name, BugTrackAttributeType.INTEGER, value);
  }

  public static @NotNull BugTrackAttribute doubleAttribute(
      final @NotNull String name, final @Nullable Double value) {
    return new BugTrackAttribute(name, BugTrackAttributeType.DOUBLE, value);
  }

  public static @NotNull BugTrackAttribute stringAttribute(
      final @NotNull String name, final @Nullable String value) {
    return new BugTrackAttribute(name, BugTrackAttributeType.STRING, value);
  }

  public static @NotNull BugTrackAttribute arrayAttribute(
      final @NotNull String name, final @Nullable Collection<?> value) {
    return new BugTrackAttribute(name, BugTrackAttributeType.ARRAY, value);
  }

  public static @NotNull BugTrackAttribute arrayAttribute(
      final @NotNull String name, final @Nullable Object[] value) {
    return new BugTrackAttribute(name, BugTrackAttributeType.ARRAY, value);
  }
}
