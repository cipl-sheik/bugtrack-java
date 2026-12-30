package com.ciplnew.bugtracking.logger;

import com.ciplnew.bugtracking.BugTrackClient;
import com.ciplnew.bugtracking.BugTrackOptions;
import org.jetbrains.annotations.NotNull;

public final class DefaultLoggerBatchProcessorFactory implements ILoggerBatchProcessorFactory {
  @Override
  public @NotNull ILoggerBatchProcessor create(
      @NotNull BugTrackOptions options, @NotNull BugTrackClient client) {
    return new LoggerBatchProcessor(options, client);
  }
}
