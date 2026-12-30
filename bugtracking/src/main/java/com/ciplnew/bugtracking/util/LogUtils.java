package com.ciplnew.bugtracking.util;

import com.ciplnew.bugtracking.ILogger;
import com.ciplnew.bugtracking.BugTrackLevel;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

@ApiStatus.Internal
public final class LogUtils {

  public static void logNotInstanceOf(
      final @NotNull Class<?> expectedClass,
      final @Nullable Object bugtrackSdkHint,
      final @NotNull ILogger logger) {
    logger.log(
        BugTrackLevel.DEBUG,
        "%s is not %s",
        bugtrackSdkHint != null ? bugtrackSdkHint.getClass().getCanonicalName() : "Hint",
        expectedClass.getCanonicalName());
  }
}
