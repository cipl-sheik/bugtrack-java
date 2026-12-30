package com.ciplnew.bugtracking.metrics;

import com.ciplnew.bugtracking.BugTrackClient;
import com.ciplnew.bugtracking.BugTrackOptions;
import org.jetbrains.annotations.NotNull;

public interface IMetricsBatchProcessorFactory {

  @NotNull
  IMetricsBatchProcessor create(
      final @NotNull BugTrackOptions options, final @NotNull BugTrackClient client);
}
