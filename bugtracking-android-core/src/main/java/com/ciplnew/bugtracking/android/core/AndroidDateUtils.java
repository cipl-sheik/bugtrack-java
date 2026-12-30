package com.ciplnew.bugtracking.android.core;

import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.BugTrackDateProvider;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

@ApiStatus.Internal
public final class AndroidDateUtils {

  private static final BugTrackDateProvider dateProvider = new BugTrackAndroidDateProvider();

  /**
   * Get the current BugTrackDate (UTC).
   *
   * <p>NOTE: options.getDateProvider() should be preferred. This is only a fallback for static
   * invocations.
   *
   * @return the UTC BugTrackDate
   * @deprecated use {@code options.getDateProvider()}.
   */
  @Deprecated
  public static @NotNull BugTrackDate getCurrentBugTrackDateTime() {
    return dateProvider.now();
  }
}
