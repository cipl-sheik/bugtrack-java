package com.ciplnew.bugtracking.logger;

import com.ciplnew.bugtracking.BugTrackClient;
import com.ciplnew.bugtracking.BugTrackOptions;
import org.jetbrains.annotations.NotNull;

public interface ILoggerBatchProcessorFactory {

  @NotNull
  ILoggerBatchProcessor create(
      final @NotNull BugTrackOptions options, final @NotNull BugTrackClient client);
}
