package com.ciplnew.bugtracking;

import java.time.Instant;
import org.jetbrains.annotations.NotNull;

/**
 * This class uses {@link Instant} to provide timestamps.
 *
 * <p>NOTE: This should only be used on Java 9+ and Android API 26+
 */
@SuppressWarnings("NewApi")
public final class BugTrackInstantDate extends BugTrackDate {
  private final @NotNull Instant date;

  public BugTrackInstantDate() {
    this(Instant.now());
  }

  public BugTrackInstantDate(final @NotNull Instant date) {
    this.date = date;
  }

  @Override
  public long nanoTimestamp() {
    // Note: No long overflow until year 2262
    return DateUtils.secondsToNanos(date.getEpochSecond()) + date.getNano();
  }
}
