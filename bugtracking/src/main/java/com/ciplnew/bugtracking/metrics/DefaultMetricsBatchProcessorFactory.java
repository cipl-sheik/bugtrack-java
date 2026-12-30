package com.ciplnew.bugtracking.metrics;

import com.ciplnew.bugtracking.BugTrackClient;
import com.ciplnew.bugtracking.BugTrackOptions;
import org.jetbrains.annotations.NotNull;

public final class DefaultMetricsBatchProcessorFactory implements IMetricsBatchProcessorFactory {
  @Override
  public @NotNull IMetricsBatchProcessor create(
      final @NotNull BugTrackOptions options, final @NotNull BugTrackClient client) {
    return new MetricsBatchProcessor(options, client);
  }
}
