package com.ciplnew.bugtracking.transport;

import com.ciplnew.bugtracking.HybridSdkApi;
import org.jetbrains.annotations.ApiStatus;

/** Date Provider to make the Transport unit testable */
@HybridSdkApi
@ApiStatus.Internal
public interface ICurrentDateProvider {

  /**
   * Returns the current time in millis
   *
   * @return the time in millis
   * @deprecated use {@link com.ciplnew.bugtracking.time.Stopwatch} or {@link com.ciplnew.bugtracking.time.Deadline} for an
   *     interval, or {@code options.getEpochClock()} for an instant.
   */
  @Deprecated
  long getCurrentTimeMillis();
}
