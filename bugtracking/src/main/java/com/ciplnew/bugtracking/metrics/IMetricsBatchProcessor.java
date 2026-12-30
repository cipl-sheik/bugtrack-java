package com.ciplnew.bugtracking.metrics;

import com.ciplnew.bugtracking.BugTrackMetricsEvent;
import org.jetbrains.annotations.NotNull;

public interface IMetricsBatchProcessor {
  void add(@NotNull BugTrackMetricsEvent event);

  void close(boolean isRestarting);

  /**
   * Flushes metrics.
   *
   * @param timeoutMillis time in milliseconds
   */
  void flush(long timeoutMillis);
}
