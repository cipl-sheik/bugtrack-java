package com.ciplnew.bugtracking.logger;

import com.ciplnew.bugtracking.BugTrackAttributes;
import com.ciplnew.bugtracking.BugTrackDate;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class BugTrackLogParameters {

  private @Nullable BugTrackDate timestamp;
  private @Nullable BugTrackAttributes attributes;
  private @NotNull String origin = "manual";
  private boolean messageAlreadyFormatted = false;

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

  public boolean isMessageAlreadyFormatted() {
    return messageAlreadyFormatted;
  }

  public void setMessageAlreadyFormatted(final boolean messageAlreadyFormatted) {
    this.messageAlreadyFormatted = messageAlreadyFormatted;
  }

  public static @NotNull BugTrackLogParameters create(
      final @Nullable BugTrackDate timestamp, final @Nullable BugTrackAttributes attributes) {
    final @NotNull BugTrackLogParameters params = new BugTrackLogParameters();

    params.setTimestamp(timestamp);
    params.setAttributes(attributes);

    return params;
  }

  public static @NotNull BugTrackLogParameters create(final @Nullable BugTrackAttributes attributes) {
    return create(null, attributes);
  }
}
