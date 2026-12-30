package com.ciplnew.bugtracking;

import com.ciplnew.bugtracking.util.UUIDGenerator;
import com.ciplnew.bugtracking.util.UUIDStringUtils;

/**
 * BugTrackUUID is a utility class for generating BugTrack-specific ID Strings. It provides methods for
 * generating BugTrack IDs and BugTrack Span IDs.
 */
public final class BugTrackUUID {

  private BugTrackUUID() {
    // A private constructor prevents callers from accidentally instantiating FastUUID objects
  }

  public static String generateBugTrackId() {
    return UUIDStringUtils.toBugTrackIdString(UUIDGenerator.randomUUID());
  }

  public static String generateSpanId() {
    return UUIDStringUtils.toBugTrackSpanIdString(UUIDGenerator.randomHalfLengthUUID());
  }
}
