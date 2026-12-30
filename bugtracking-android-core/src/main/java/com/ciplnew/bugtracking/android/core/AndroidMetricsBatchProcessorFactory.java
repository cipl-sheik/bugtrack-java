package com.ciplnew.bugtracking.android.core;

import com.ciplnew.bugtracking.BugTrackClient;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.metrics.IMetricsBatchProcessor;
import com.ciplnew.bugtracking.metrics.IMetricsBatchProcessorFactory;
import org.jetbrains.annotations.NotNull;

public final class AndroidMetricsBatchProcessorFactory implements IMetricsBatchProcessorFactory {
  @Override
  public @NotNull IMetricsBatchProcessor create(
      final @NotNull BugTrackOptions options, final @NotNull BugTrackClient client) {
    return new AndroidMetricsBatchProcessor(options, client);
  }
}
