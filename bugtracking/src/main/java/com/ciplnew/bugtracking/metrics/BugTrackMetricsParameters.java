package com.ciplnew.bugtracking.metrics;

import com.ciplnew.bugtracking.Hint;
import com.ciplnew.bugtracking.BugTrackAttributes;
import com.ciplnew.bugtracking.BugTrackDate;
import java.util.Map;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BugTrackMetricsParameters {

  private @Nullable BugTrackDate timestamp;
  private @Nullable BugTrackAttributes attributes;
  private @NotNull String origin = "manual";

  private @Nullable Hint hint = null;

  public @Nullable BugTrackDate getTimestamp() {
    return timestamp;
  }

  public void setTimestamp(final @Nullable BugTrackDate timestamp) {
    this.timestamp = timestamp;
  }

  public @Nullable BugTrackAttributes getAttributes() {
    return attributes;
  }

  public void setAttributes(final @Nullable BugTrackAttributes attributes) {
    this.attributes = attributes;
  }

  public @NotNull String getOrigin() {
    return origin;
  }

  public void setOrigin(final @NotNull String origin) {
    this.origin = origin;
  }

  public @Nullable Hint getHint() {
    return hint;
  }

  public void setHint(final @Nullable Hint hint) {
    this.hint = hint;
  }

  public static @NotNull BugTrackMetricsParameters create(
      final @Nullable BugTrackDate timestamp, final @Nullable BugTrackAttributes attributes) {
    final @NotNull BugTrackMetricsParameters params = new BugTrackMetricsParameters();

    params.setTimestamp(timestamp);
    params.setAttributes(attributes);

    return params;
  }

  public static @NotNull BugTrackMetricsParameters create(
      final @Nullable BugTrackAttributes attributes) {
    return create(null, attributes);
  }

  /**
   * A shortcut for BugTrackMetricsParameters.create(BugTrackAttributes.fromMap())
   *
   * @param attributes a map of attributes
   * @return parameters
   */
  public static @NotNull BugTrackMetricsParameters create(
      final @Nullable Map<String, Object> attributes) {
    return create(null, BugTrackAttributes.fromMap(attributes));
  }
}
