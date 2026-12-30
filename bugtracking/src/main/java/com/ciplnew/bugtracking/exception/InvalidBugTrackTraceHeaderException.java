package com.ciplnew.bugtracking.exception;

import com.ciplnew.bugtracking.BugTrackTraceHeader;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Thrown when {@link BugTrackTraceHeader} fails to create because of the invalid value of the
 * "bugtrack-trace" header field.
 */
public final class InvalidBugTrackTraceHeaderException extends Exception {
  private static final long serialVersionUID = -8353316997083420940L;
  private final @NotNull String bugtrackTraceHeader;

  public InvalidBugTrackTraceHeaderException(final @NotNull String bugtrackTraceHeader) {
    this(bugtrackTraceHeader, null);
  }

  public InvalidBugTrackTraceHeaderException(
      final @NotNull String bugtrackTraceHeader, final @Nullable Throwable cause) {
    super("bugtrack-trace header does not conform to expected format: " + bugtrackTraceHeader, cause);
    this.bugtrackTraceHeader = bugtrackTraceHeader;
  }

  public @NotNull String getBugTrackTraceHeader() {
    return bugtrackTraceHeader;
  }
}
