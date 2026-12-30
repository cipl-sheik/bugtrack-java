package com.ciplnew.bugtracking.android.core;

import com.ciplnew.bugtracking.HybridSdkApi;
import org.jetbrains.annotations.ApiStatus;

/** Result of querying frame delay for a given time range. */
@HybridSdkApi
@ApiStatus.Internal
public final class BugTrackFramesDelayResult {

  private final double delaySeconds;
  private final int framesContributingToDelayCount;

  public BugTrackFramesDelayResult(
      final double delaySeconds, final int framesContributingToDelayCount) {
    this.delaySeconds = delaySeconds;
    this.framesContributingToDelayCount = framesContributingToDelayCount;
  }

  /**
   * Returns the total frame delay in seconds, or -1 if incalculable (e.g. no frame data available).
   */
  public double getDelaySeconds() {
    return delaySeconds;
  }

  /** Returns the number of frames that contributed to the delay (slow + frozen frames). */
  public int getFramesContributingToDelayCount() {
    return framesContributingToDelayCount;
  }
}
