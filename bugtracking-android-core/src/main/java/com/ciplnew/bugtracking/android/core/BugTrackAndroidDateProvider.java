package com.ciplnew.bugtracking.android.core;

import com.ciplnew.bugtracking.HybridSdkApi;
import com.ciplnew.bugtracking.BugTrackDate;
import com.ciplnew.bugtracking.BugTrackDateProvider;
import com.ciplnew.bugtracking.BugTrackNanotimeDateProvider;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

/**
 * This {@link BugTrackDateProvider} will use a combination of {@link java.util.Date} and
 * System.nanoTime() on Android. During testing we discovered that {@link java.time.Instant} only
 * offers ms precision if the build has desugaring enabled. Event without desugaring only API 33
 * offered higher precision. More info can be found here:
 * https://github.com/getbugtrack/bugtrack-java/pull/2451
 */
@HybridSdkApi
@ApiStatus.Internal
public final class BugTrackAndroidDateProvider implements BugTrackDateProvider {

  private @NotNull BugTrackDateProvider dateProvider = new BugTrackNanotimeDateProvider();

  @Override
  public BugTrackDate now() {
    return dateProvider.now();
  }
}
