package com.ciplnew.bugtracking.android.core;

import com.ciplnew.bugtracking.BugTrackClient;
import com.ciplnew.bugtracking.BugTrackOptions;
import com.ciplnew.bugtracking.logger.ILoggerBatchProcessor;
import com.ciplnew.bugtracking.logger.ILoggerBatchProcessorFactory;
import org.jetbrains.annotations.NotNull;

public final class AndroidLoggerBatchProcessorFactory implements ILoggerBatchProcessorFactory {
  @Override
  public @NotNull ILoggerBatchProcessor create(
      @NotNull BugTrackOptions options, @NotNull BugTrackClient client) {
    return new AndroidLoggerBatchProcessor(options, client);
  }
}
