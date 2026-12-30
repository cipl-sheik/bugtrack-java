package com.ciplnew.bugtracking;

public final class BugTrackLongDate extends BugTrackDate {
  private final long nanos;

  public BugTrackLongDate(final long nanos) {
    this.nanos = nanos;
  }

  @Override
  public long nanoTimestamp() {
    return nanos;
  }
}
